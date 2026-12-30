package com.shrinkee;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A local stand-in for the API that answers by named scenario and records what it receives. */
final class StubServer implements AutoCloseable {
    static final class Seen {
        String method;
        String path;
        Map<String, String> headers = new LinkedHashMap<>();
        Map<String, String> fields = new LinkedHashMap<>();
        String filename;
        int fileBytes = -1;
        String fileSha1;
        long at;
        String test;
    }

    private static final byte[] IMAGE = "RIFF....WEBPstub-image-bytes".getBytes(StandardCharsets.ISO_8859_1);
    private static final Pattern DISPOSITION_NAME = Pattern.compile("[; ]name=\"([^\"]*)\"");
    private static final Pattern DISPOSITION_FILE = Pattern.compile("[; ]filename=\"((?:[^\"\\\\]|\\\\.)*)\"");

    private final HttpServer server;
    private final List<Seen> seen = Collections.synchronizedList(new ArrayList<>());
    private final AtomicInteger served = new AtomicInteger();
    private final AtomicInteger inFlight = new AtomicInteger();
    private final AtomicInteger peak = new AtomicInteger();
    private volatile String scenario = "ok";
    private volatile boolean abandoned;
    volatile String currentTest = "";

    StubServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(Executors.newFixedThreadPool(32));
        server.createContext("/", this::handle);
        server.start();
    }

    String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    void scenario(String scenario) {
        // A request that an earlier test cancelled may still be on its way; let it finish first.
        long until = System.nanoTime() + 5_000_000_000L;
        while (inFlight.get() > 0 && System.nanoTime() < until) {
            sleep(20);
        }
        this.scenario = scenario;
        seen.clear();
        served.set(0);
        peak.set(0);
        abandoned = false;
    }

    List<Seen> requests() {
        synchronized (seen) {
            return new ArrayList<>(seen);
        }
    }

    /** True when the client closed the connection before a dripped answer was complete. */
    boolean abandoned() {
        return abandoned;
    }

    int peakInFlight() {
        return peak.get();
    }

    @Override
    public void close() {
        server.stop(0);
        ((java.util.concurrent.ExecutorService) server.getExecutor()).shutdownNow();
    }

    private void handle(HttpExchange exchange) throws IOException {
        int now = inFlight.incrementAndGet();
        peak.accumulateAndGet(now, Math::max);
        try {
            respond(exchange);
        } finally {
            inFlight.decrementAndGet();
        }
    }

    private void respond(HttpExchange exchange) throws IOException {
        byte[] body = readAll(exchange.getRequestBody());
        Seen entry = new Seen();
        entry.method = exchange.getRequestMethod();
        entry.path = exchange.getRequestURI().getPath();
        entry.at = System.nanoTime();
        entry.test = currentTest;
        exchange.getRequestHeaders().forEach(
                (name, values) -> entry.headers.put(name.toLowerCase(Locale.ROOT), values.get(0)));
        parse(entry, body);
        seen.add(entry);
        int count = served.incrementAndGet();

        String[] parts = (scenario + "::").split(":", -1);
        String kind = parts[0];
        String a = parts[1];
        String b = parts[2];
        if (kind.equals("slow")) {
            sleep(Long.parseLong(a));
        }
        if (entry.path.equals("/v1/whoami") && !kind.equals("error")) {
            String who = "{\"userId\":\"u1\",\"apiKeyId\":\"k1\",\"accountId\":\"a1\","
                    + "\"organization\":\"o1\",\"workspaceId\":\"w1\",\"workspaceName\":\"Team\"}";
            send(exchange, 200, "application/json", Map.of(), who.getBytes(StandardCharsets.UTF_8));
            return;
        }
        if (kind.equals("error")) {
            Map<String, String> extra = new LinkedHashMap<>();
            if (b.equals("retry")) {
                extra.put("Retry-After", "0");
            } else if (b.equals("date")) {
                extra.put("Retry-After", httpDate(30));
            }
            error(exchange, Integer.parseInt(a), extra);
            return;
        }
        if (kind.equals("errorcode")) {
            Map<String, String> headers = Map.of("X-Request-Id", "req_err", "Retry-After", "40000");
            String failure = "{\"error\":{\"code\":\"" + b + "\",\"message\":\"stub\",\"details\":{}}}";
            send(exchange, Integer.parseInt(a), "application/json", headers, failure.getBytes(StandardCharsets.UTF_8));
            return;
        }
        if (kind.equals("flaky") && count <= Integer.parseInt(a)) {
            error(exchange, Integer.parseInt(b), Map.of("Retry-After", "0"));
            return;
        }
        if (kind.equals("flaky-date") && count <= Integer.parseInt(a)) {
            error(exchange, Integer.parseInt(b), Map.of("Retry-After", httpDate(-5)));
            return;
        }
        if (kind.equals("html")) {
            send(exchange, 502, "text/html", Map.of(), "<html>Bad gateway</html>".getBytes(StandardCharsets.UTF_8));
            return;
        }
        if (kind.equals("empty")) {
            send(exchange, 500, null, Map.of(), new byte[0]);
            return;
        }
        if (kind.equals("brokenjson")) {
            send(exchange, 500, "application/json", Map.of(), "{not json".getBytes(StandardCharsets.UTF_8));
            return;
        }
        if (kind.equals("original-kept")) {
            Map<String, String> kept = Map.of("X-Request-Id", "req_ok", "X-Shrinkee-Result", "original-kept");
            send(exchange, 200, "image/png", kept, IMAGE);
            return;
        }
        if (kind.equals("drip")) {
            drip(exchange);
            return;
        }
        if (kind.equals("cut")) {
            exchange.getResponseHeaders().add("Content-Type", "image/webp");
            exchange.sendResponseHeaders(200, 100000);
            exchange.getResponseBody().write(new byte[10]);
            exchange.getResponseBody().flush();
            exchange.close();
            return;
        }
        send(exchange, 200, "image/webp", Map.of("X-Request-Id", "req_ok"), IMAGE);
    }

    /** The headers at once, then a byte every 200 ms for three seconds. */
    private void drip(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().add("Content-Type", "image/webp");
        exchange.sendResponseHeaders(200, 15);
        try (OutputStream out = exchange.getResponseBody()) {
            for (int i = 0; i < 15; i++) {
                sleep(200);
                out.write('x');
                out.flush();
            }
        } catch (IOException gone) {
            abandoned = true;
        }
        exchange.close();
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String httpDate(int secondsFromNow) {
        ZonedDateTime at = ZonedDateTime.now(ZoneOffset.UTC).plusSeconds(secondsFromNow);
        return DateTimeFormatter.RFC_1123_DATE_TIME.format(at);
    }

    private static void error(HttpExchange exchange, int status, Map<String, String> extra) throws IOException {
        Map<String, String> headers = new LinkedHashMap<>(extra);
        headers.put("X-Request-Id", "req_err");
        String json = "{\"error\":{\"code\":\"E_" + status + "\",\"message\":\"stub E_" + status
                + "\",\"details\":{\"docs_url\":\"https://shrinkee.com/docs/errors#E_" + status + "\"}}}";
        send(exchange, status, "application/json", headers, json.getBytes(StandardCharsets.UTF_8));
    }

    private static void send(
            HttpExchange exchange, int status, String type, Map<String, String> headers, byte[] payload)
            throws IOException {
        if (type != null) {
            exchange.getResponseHeaders().add("Content-Type", type);
        }
        headers.forEach((name, value) -> exchange.getResponseHeaders().add(name, value));
        exchange.sendResponseHeaders(status, payload.length == 0 ? -1 : payload.length);
        if (payload.length > 0) {
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(payload);
            }
        }
        exchange.close();
    }

    private static byte[] readAll(InputStream in) throws IOException {
        return in.readAllBytes();
    }

    private static void parse(Seen entry, byte[] body) {
        String type = entry.headers.get("content-type");
        if (type == null || !type.contains("boundary=")) {
            return;
        }
        String boundary = "--" + type.substring(type.indexOf("boundary=") + 9);
        String text = new String(body, StandardCharsets.ISO_8859_1);
        String[] parts = text.split(Pattern.quote(boundary));
        for (int i = 1; i < parts.length; i++) {
            String part = parts[i];
            int split = part.indexOf("\r\n\r\n");
            if (split < 0) {
                continue;
            }
            String head = part.substring(0, split);
            String value = part.substring(split + 4);
            if (value.endsWith("\r\n")) {
                value = value.substring(0, value.length() - 2);
            }
            Matcher name = DISPOSITION_NAME.matcher(head);
            if (!name.find()) {
                continue;
            }
            Matcher file = DISPOSITION_FILE.matcher(head);
            if (file.find()) {
                byte[] rawName = file.group(1).getBytes(StandardCharsets.ISO_8859_1);
                entry.filename = new String(rawName, StandardCharsets.UTF_8);
                byte[] bytes = value.getBytes(StandardCharsets.ISO_8859_1);
                entry.fileBytes = bytes.length;
                try {
                    StringBuilder hex = new StringBuilder();
                    for (byte x : MessageDigest.getInstance("SHA-1").digest(bytes)) {
                        hex.append(String.format("%02x", x));
                    }
                    entry.fileSha1 = hex.toString();
                } catch (java.security.NoSuchAlgorithmException e) {
                    throw new IllegalStateException(e);
                }
            } else {
                String decoded = new String(value.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
                entry.fields.put(name.group(1), decoded);
            }
        }
    }
}
