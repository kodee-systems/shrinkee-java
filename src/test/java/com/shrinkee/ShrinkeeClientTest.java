package com.shrinkee;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ShrinkeeClientTest {
    private static final String KEY = "shk_test_conformance_key";
    private static final Path FIXTURE = Path.of("fixtures", "sample-400x300.png");
    private static StubServer stub;

    @BeforeAll
    static void start() throws IOException {
        stub = new StubServer();
    }

    @AfterAll
    static void stop() {
        stub.close();
    }

    @BeforeEach
    void reset(org.junit.jupiter.api.TestInfo info) {
        stub.scenario("ok");
        stub.currentTest = info.getDisplayName();
    }

    private static ShrinkeeClient client() {
        return ShrinkeeClient.builder().apiKey(KEY).baseUrl(stub.url()).build();
    }

    private static ShrinkeeClient client(int retries) {
        return ShrinkeeClient.builder().apiKey(KEY).baseUrl(stub.url()).maxRetries(retries).build();
    }

    private static String sha1(byte[] data) throws Exception {
        StringBuilder hex = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-1").digest(data)) {
            hex.append(String.format("%02x", b));
        }
        return hex.toString();
    }

    @Test
    void theVersionIsTheOneInThePom() throws IOException {
        String pom = Files.readString(Path.of("pom.xml"));
        // The first version element of a pom is the project's own.
        Matcher version = Pattern.compile("<version>([^<]+)</version>").matcher(pom);
        assertTrue(version.find());
        assertEquals(ShrinkeeClient.VERSION, version.group(1));
    }

    @Test
    void processSendsTheRightRequest() {
        ProcessOptions options = ProcessOptions.builder().format("webp").quality(80).build();
        ImageResult result = client().process(Input.path(FIXTURE), options);
        StubServer.Seen request = stub.requests().get(0);
        assertEquals("POST", request.method);
        assertEquals("/v1/process", request.path);
        assertEquals("Bearer " + KEY, request.headers.get("authorization"));
        assertEquals("webp", request.fields.get("format"));
        assertEquals("80", request.fields.get("quality"));
        assertEquals(2, request.fields.size());
        assertEquals("sample-400x300.png", request.filename);
        assertEquals("image/webp", result.getContentType());
        assertEquals("req_ok", result.getRequestId().orElse(null));
        assertFalse(result.isOriginalKept());
        assertEquals("RIFF....WEBPstub-image-bytes", new String(result.getData(), StandardCharsets.ISO_8859_1));
    }

    @Test
    void omittedOptionsAreNotSent() {
        client().optimize(FIXTURE);
        StubServer.Seen request = stub.requests().get(0);
        assertEquals("/v1/optimize", request.path);
        assertTrue(request.fields.isEmpty());
    }

    @Test
    void resizeSendsItsFieldsOnly() {
        client().resize(Input.path(FIXTURE), ResizeOptions.builder().width(400).resizeMode("fit").build());
        StubServer.Seen request = stub.requests().get(0);
        assertEquals("/v1/resize", request.path);
        assertEquals(2, request.fields.size());
        assertEquals("400", request.fields.get("width"));
        assertEquals("fit", request.fields.get("resize_mode"));
    }

    @Test
    void whoami() {
        Whoami who = client().whoami();
        assertEquals("w1", who.getWorkspaceId());
        assertEquals("Team", who.getWorkspaceName());
        assertEquals("GET", stub.requests().get(0).method);
    }

    @ParameterizedTest
    @ValueSource(strings = {"webp", "avif", "jpeg", "png", "jxl"})
    void everyOutputFormatIsSent(String format) {
        client().process(Input.path(FIXTURE), ProcessOptions.builder().format(format).build());
        assertEquals(format, stub.requests().get(0).fields.get("format"));
    }

    @Test
    void qualityBoundsAndBadFormats() {
        client().process(Input.path(FIXTURE), ProcessOptions.builder().quality(1).build());
        client().process(Input.path(FIXTURE), ProcessOptions.builder().quality(100).build());
        assertEquals(2, stub.requests().size());
        for (int bad : new int[] {0, 101, -5}) {
            ShrinkeeApiException error = assertThrows(ShrinkeeApiException.class,
                    () -> client().process(Input.path(FIXTURE), ProcessOptions.builder().quality(bad).build()));
            assertEquals("INVALID_REQUEST", error.getCode());
        }
        assertThrows(ShrinkeeApiException.class,
                () -> client().process(Input.path(FIXTURE), ProcessOptions.builder().format("gif").build()));
        assertEquals(2, stub.requests().size());
    }

    @Test
    void resizeNeedsASize() {
        ResizeOptions noSize = ResizeOptions.builder().build();
        assertThrows(ShrinkeeApiException.class, () -> client().resize(Input.path(FIXTURE), noSize));
        ResizeOptions badMode = ResizeOptions.builder().width(10).resizeMode("stretch").build();
        assertThrows(ShrinkeeApiException.class, () -> client().resize(Input.path(FIXTURE), badMode));
        assertTrue(stub.requests().isEmpty());
    }

    @Test
    void pathBytesAndStreamSendTheSameBytes() throws Exception {
        byte[] bytes = Files.readAllBytes(FIXTURE);
        client().process(Input.bytes(bytes, "from bytes.png"), ProcessOptions.none());
        client().process(Input.stream(new ByteArrayInputStream(bytes), "from stream.png"), ProcessOptions.none());
        client().process(Input.path(FIXTURE), ProcessOptions.none());
        List<StubServer.Seen> requests = stub.requests();
        assertEquals(3, requests.size());
        for (StubServer.Seen request : requests) {
            assertEquals(bytes.length, request.fileBytes);
            assertEquals(sha1(bytes), request.fileSha1);
        }
        assertEquals("from bytes.png", requests.get(0).filename);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "my holiday photo.png",
        "Športový deň ľščťžýáíé.png",
        "say \"hi\" and it's fine.png",
        "archive.2024.06.final.v2.png",
        "日本語のファイル.png",
    })
    void oddFileNamesArriveWhole(String name) throws Exception {
        client().process(Input.bytes(Files.readAllBytes(FIXTURE), name), ProcessOptions.none());
        String sent = stub.requests().get(0).filename;
        assertEquals(name, sent.replace("%22", "\""));
    }

    @Test
    void originalKeptIsReported() {
        stub.scenario("original-kept");
        ImageResult result = client().optimize(FIXTURE);
        assertTrue(result.isOriginalKept());
        assertEquals("image/png", result.getContentType());
    }

    @ParameterizedTest
    @ValueSource(ints = {401, 402, 403, 409, 413, 415, 422, 500})
    void errorEnvelope(int status) {
        stub.scenario("error:" + status);
        ShrinkeeApiException error = assertThrows(ShrinkeeApiException.class, () -> client(0).process(FIXTURE));
        assertEquals(status, error.getStatus());
        assertEquals("E_" + status, error.getCode());
        assertEquals("stub E_" + status, error.getMessage());
        assertEquals("req_err", error.getRequestId().orElse(null));
        assertEquals("https://shrinkee.com/docs/errors#E_" + status, error.getDocsUrl().orElse(null));
    }

    @Test
    void htmlEmptyAndBrokenJsonBodies() {
        String[][] cases = {{"html", "502"}, {"empty", "500"}, {"brokenjson", "500"}};
        for (String[] c : cases) {
            stub.scenario(c[0]);
            ShrinkeeApiException error = assertThrows(ShrinkeeApiException.class, () -> client(0).process(FIXTURE));
            assertEquals(Integer.parseInt(c[1]), error.getStatus());
            assertEquals("HTTP_ERROR", error.getCode());
        }
    }

    @Test
    void retriesKeepTheSameKeyAndGiveUpAfterTwo() {
        stub.scenario("flaky:2:429");
        client().process(FIXTURE);
        Set<String> keys = new HashSet<>();
        stub.requests().forEach(r -> keys.add(r.headers.get("idempotency-key")));
        assertEquals(3, stub.requests().size());
        assertEquals(1, keys.size());

        stub.scenario("flaky:9:503");
        ShrinkeeApiException error = assertThrows(ShrinkeeApiException.class, () -> client().process(FIXTURE));
        assertEquals(503, error.getStatus());
        assertEquals(3, stub.requests().size());
    }

    @Test
    void aDailyCapAnswerIsNotRetried() {
        stub.scenario("errorcode:429:DAILY_CAP_REACHED");
        ShrinkeeApiException error = assertThrows(ShrinkeeApiException.class, () -> client().process(FIXTURE));
        assertEquals("DAILY_CAP_REACHED", error.getCode());
        assertEquals(1, stub.requests().size());
    }

    @Test
    void otherClientErrorsAndWhoamiAreNotRetried() {
        stub.scenario("error:422:retry");
        assertThrows(ShrinkeeApiException.class, () -> client().process(FIXTURE));
        assertEquals(1, stub.requests().size());
        stub.scenario("error:503:retry");
        assertThrows(ShrinkeeApiException.class, () -> client().whoami());
        assertEquals(1, stub.requests().size());
    }

    @Test
    void retryAfterAsSecondsAndAsAnHttpDate() {
        assertEquals(12.0, Answers.retryAfter("12"));
        for (String junk : new String[] {"12.5", "-1", "inf", "soon"}) {
            assertNull(Answers.retryAfter(junk), junk);
        }
        java.time.ZonedDateTime now = java.time.ZonedDateTime.now(java.time.ZoneOffset.UTC);
        DateTimeFormatter httpDate = DateTimeFormatter.RFC_1123_DATE_TIME;
        Double future = Answers.retryAfter(httpDate.format(now.plusSeconds(30)));
        assertTrue(future != null && Math.abs(future - 30) < 2, "future date: " + future);
        assertEquals(0.0, Answers.retryAfter(httpDate.format(now.minusSeconds(30))));
        stub.scenario("flaky-date:1:429");
        long started = System.nanoTime();
        client().process(FIXTURE);
        assertTrue(Duration.ofNanos(System.nanoTime() - started).toSeconds() < 2);
        assertEquals(2, stub.requests().size());
        stub.scenario("error:429:date");
        ShrinkeeApiException error = assertThrows(ShrinkeeApiException.class, () -> client(0).process(FIXTURE));
        assertTrue(Math.abs(error.getRetryAfterSeconds().orElse(0.0) - 30) < 2);
    }

    @Test
    void idempotencyKeys() {
        client().process(FIXTURE);
        client().process(FIXTURE);
        client().process(Input.path(FIXTURE), ProcessOptions.builder().idempotencyKey("my-own-key-0001").build());
        List<StubServer.Seen> requests = stub.requests();
        String first = requests.get(0).headers.get("idempotency-key");
        assertTrue(first.length() >= 8 && first.length() <= 128);
        assertNotEquals(first, requests.get(1).headers.get("idempotency-key"));
        assertEquals("my-own-key-0001", requests.get(2).headers.get("idempotency-key"));
        for (String bad : new String[] {"short", "k".repeat(129)}) {
            ShrinkeeApiException error = assertThrows(ShrinkeeApiException.class,
                    () -> client().process(Input.path(FIXTURE), ProcessOptions.builder().idempotencyKey(bad).build()));
            assertEquals("INVALID_IDEMPOTENCY_KEY", error.getCode());
        }
    }

    @Test
    void anEmptyKeyIsRefusedBeforeARequest() {
        ShrinkeeClient empty = ShrinkeeClient.builder().apiKey("   ").baseUrl(stub.url()).build();
        ShrinkeeApiException error = assertThrows(ShrinkeeApiException.class, () -> empty.process(FIXTURE));
        assertEquals("MISSING_API_KEY", error.getCode());
        assertTrue(stub.requests().isEmpty());
    }

    @Test
    void aBaseUrlWithATrailingSlashWorks() {
        ShrinkeeClient.builder().apiKey(KEY).baseUrl(stub.url() + "/").build().process(FIXTURE);
        assertEquals("/v1/process", stub.requests().get(0).path);
    }

    @Test
    void theKeyIsNeverInTheTextForms() {
        ShrinkeeClient client = client();
        assertFalse(client.toString().contains(KEY));
        stub.scenario("error:401");
        ShrinkeeApiException error = assertThrows(ShrinkeeApiException.class, () -> client(0).process(FIXTURE));
        assertFalse(String.valueOf(error).contains(KEY));
        assertFalse(error.getDetails().toString().contains(KEY));
    }

    @Test
    void aTimeoutIsANetworkError() {
        stub.scenario("slow:1500");
        ShrinkeeClient slow = ShrinkeeClient.builder().apiKey(KEY).baseUrl(stub.url()).maxRetries(0)
                .timeout(Duration.ofMillis(300)).build();
        ShrinkeeApiException error = assertThrows(ShrinkeeApiException.class, () -> slow.process(FIXTURE));
        assertEquals("NETWORK_ERROR", error.getCode());
        assertEquals(0, error.getStatus());
    }

    @Test
    void theTimeLimitCoversTheBodyAndEndsTheTransfer() throws InterruptedException {
        stub.scenario("drip");
        ShrinkeeClient limited = ShrinkeeClient.builder().apiKey(KEY).baseUrl(stub.url()).maxRetries(0)
                .timeout(Duration.ofSeconds(1)).build();
        long started = System.nanoTime();
        assertEquals("NETWORK_ERROR",
                assertThrows(ShrinkeeApiException.class, () -> limited.process(FIXTURE)).getCode());
        assertTrue(System.nanoTime() - started < 2_500_000_000L);
        long until = System.nanoTime() + 1_500_000_000L;
        while (!stub.abandoned() && System.nanoTime() < until) {
            Thread.sleep(50);
        }
        assertTrue(stub.abandoned(), "the answer was still being read after the time limit");
    }

    @Test
    void aConnectionCutInTheMiddleOfTheBodyIsANetworkError() {
        stub.scenario("cut");
        ShrinkeeApiException error = assertThrows(ShrinkeeApiException.class, () -> client(0).process(FIXTURE));
        assertEquals("NETWORK_ERROR", error.getCode());
    }

    @Test
    void anUnreachableServerIsANetworkErrorAfterTheRetries() {
        ShrinkeeClient dead = ShrinkeeClient.builder().apiKey(KEY).baseUrl("http://127.0.0.1:1").maxRetries(1).build();
        ShrinkeeApiException error = assertThrows(ShrinkeeApiException.class, () -> dead.process(FIXTURE));
        assertEquals("NETWORK_ERROR", error.getCode());
    }

    @Test
    void cancellingTheFutureCancelsTheRequest() {
        stub.scenario("slow:3000");
        CompletableFuture<ImageResult> future = client(0).processAsync(Input.path(FIXTURE), ProcessOptions.none());
        awaitARequest();
        future.cancel(true);
        assertThrows(CancellationException.class, future::join);
    }

    @Test
    void theAsyncFormsFailWithTheSameException() {
        CompletableFuture<ImageResult> future = client()
                .processAsync(Input.path(FIXTURE), ProcessOptions.builder().quality(0).build());
        CompletionException wrapped = assertThrows(CompletionException.class, future::join);
        assertTrue(wrapped.getCause() instanceof ShrinkeeApiException);
    }

    @Test
    void oneClientServesManyThreads() throws Exception {
        ShrinkeeClient shared = client();
        List<Thread> threads = new ArrayList<>();
        AtomicInteger ok = new AtomicInteger();
        for (int i = 0; i < 12; i++) {
            Thread t = new Thread(() -> {
                for (int j = 0; j < 5; j++) {
                    if (shared.process(FIXTURE).getData().length > 0) {
                        ok.incrementAndGet();
                    }
                }
            });
            threads.add(t);
            t.start();
        }
        for (Thread t : threads) {
            t.join();
        }
        assertEquals(60, ok.get());
        Set<String> keys = new HashSet<>();
        stub.requests().forEach(r -> keys.add(r.headers.get("idempotency-key")));
        assertEquals(60, keys.size());
    }

    @Test
    void anEmptyInputIsRefusedBeforeARequest() throws IOException {
        Path empty = Files.createTempFile("empty", ".png");
        try {
            List<Input> inputs = List.of(
                    Input.path(empty),
                    Input.bytes(new byte[0]),
                    Input.stream(new ByteArrayInputStream(new byte[0]), "empty.png"));
            for (Input input : inputs) {
                ShrinkeeApiException error = assertThrows(
                        ShrinkeeApiException.class, () -> client().process(input, ProcessOptions.none()));
                assertEquals("INVALID_REQUEST", error.getCode());
            }
            List<ManyResult> results = drain(client().processMany(List.of(empty), webp()));
            assertEquals("INVALID_REQUEST", results.get(0).getError().get().getCode());
        } finally {
            Files.delete(empty);
        }
        assertTrue(stub.requests().isEmpty());
    }

    @Test
    void interruptingABlockingCallCancelsIt() throws InterruptedException {
        stub.scenario("slow:3000");
        AtomicReference<Throwable> thrown = new AtomicReference<>();
        Thread caller = new Thread(() -> {
            try {
                client(0).process(FIXTURE);
            } catch (RuntimeException e) {
                thrown.set(e);
            }
        });
        caller.start();
        awaitARequest();
        caller.interrupt();
        caller.join(1000);
        assertFalse(caller.isAlive(), "the call still waits");
        assertTrue(thrown.get() instanceof CancellationException, String.valueOf(thrown.get()));
    }

    private static void awaitARequest() {
        long until = System.nanoTime() + 5_000_000_000L;
        while (stub.requests().isEmpty() && System.nanoTime() < until) {
            Thread.onSpinWait();
        }
    }

    private static ManyOptions webp() {
        return ManyOptions.optimize(ProcessOptions.builder().format("webp").build());
    }

    // ---- processMany ---------------------------------------------------------------------------------

    private static List<Path> paths(int n) {
        List<Path> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            out.add(FIXTURE);
        }
        return out;
    }

    private static List<ManyResult> drain(ManyStream stream) {
        List<ManyResult> out = new ArrayList<>();
        try (ManyStream s = stream) {
            while (s.hasNext()) {
                out.add(s.next());
            }
        }
        return out;
    }

    @Test
    void processManyReturnsOneResultPerFile() {
        ManyOptions options = ManyOptions.optimize(ProcessOptions.builder().format("webp").quality(70).build());
        List<ManyResult> results = drain(client().processMany(paths(7), options));
        assertEquals(7, results.size());
        results.forEach(r -> assertTrue(r.isOk()));
        List<StubServer.Seen> requests = stub.requests();
        Set<String> keys = new HashSet<>();
        requests.forEach(r -> keys.add(r.headers.get("idempotency-key")));
        assertEquals(7, keys.size(), "every image has its own key");
        assertEquals("/v1/optimize", requests.get(0).path);
        assertEquals("70", requests.get(0).fields.get("quality"));
    }

    @Test
    void processManyKeepsAtMostNInFlightAndRunsThemInParallel() {
        stub.scenario("slow:250");
        long started = System.nanoTime();
        ManyOptions four = ManyOptions.optimize(ProcessOptions.none()).concurrency(4);
        List<ManyResult> results = drain(client().processMany(paths(8), four));
        long millis = (System.nanoTime() - started) / 1_000_000;
        assertEquals(8, results.size());
        assertTrue(stub.peakInFlight() <= 4, "peak " + stub.peakInFlight());
        assertTrue(stub.peakInFlight() >= 2, "peak " + stub.peakInFlight());
        assertTrue(millis < 1800, "took " + millis + " ms");
    }

    @Test
    void processManyReadsTheListLazily() {
        AtomicInteger pulled = new AtomicInteger();
        Iterator<ManyInput> source = new Iterator<ManyInput>() {
            @Override
            public boolean hasNext() {
                return pulled.get() < 100_000;
            }

            @Override
            public ManyInput next() {
                if (!hasNext()) {
                    throw new NoSuchElementException();
                }
                return ManyInput.of("n" + pulled.incrementAndGet(), Input.path(FIXTURE));
            }
        };
        int seen = 0;
        try (ManyStream stream = client().processMany(source, ManyOptions.optimize(ProcessOptions.none()))) {
            while (stream.hasNext() && seen < 20) {
                assertTrue(stream.next().isOk());
                seen++;
            }
        }
        assertTrue(pulled.get() < 40, "pulled " + pulled.get());
    }

    @Test
    void oneFailureDoesNotStopTheRun() {
        List<Path> items = List.of(FIXTURE, Path.of("no", "such", "file.png"), FIXTURE);
        List<ManyResult> results = drain(client().processMany(items, ManyOptions.optimize(ProcessOptions.none())));
        assertEquals(3, results.size());
        long failed = results.stream().filter(r -> !r.isOk()).count();
        assertEquals(1, failed);
        assertEquals(2, stub.requests().size());
    }

    @Test
    void aFatalErrorStopsSchedulingAndMarksTheRest() {
        stub.scenario("error:402");
        ManyOptions one = ManyOptions.optimize(ProcessOptions.none()).concurrency(1);
        List<ManyResult> results = drain(client().processMany(paths(12), one));
        assertEquals(12, results.size());
        assertEquals(402, results.get(0).getError().get().getStatus());
        long aborted = results.stream().filter(r -> r.getError().isPresent()
                && r.getError().get().getCode().equals("ABORTED_AFTER_FATAL")).count();
        assertEquals(11, aborted);
        assertEquals(1, stub.requests().size());
        assertEquals("E_402", results.get(1).getError().get().getDetails().get("code"));
    }

    @Test
    void aFileOver50MiBIsRefusedWithoutARequest() throws IOException {
        Path big = Files.createTempFile("big", ".bin");
        try (RandomAccessFile file = new RandomAccessFile(big.toFile(), "rw")) {
            file.setLength(50L * 1024 * 1024 + 1);
        }
        try {
            ManyStream stream = client().processMany(List.of(big), ManyOptions.optimize(ProcessOptions.none()));
            List<ManyResult> results = drain(stream);
            assertEquals("HTTP_LIMIT_EXCEEDED", results.get(0).getError().get().getCode());
            assertEquals(413, results.get(0).getError().get().getStatus());
            assertTrue(stub.requests().isEmpty());
        } finally {
            Files.delete(big);
        }
    }

    @Test
    void processManyResizeUsesTheResizeFieldsAndIds() {
        List<ManyInput> inputs = List.of(
                ManyInput.of("one", Input.path(FIXTURE)),
                ManyInput.of("two", Input.bytes(new byte[] {1, 2, 3})));
        List<ManyResult> results = drain(client().processMany(inputs.iterator(),
                ManyOptions.resize(ResizeOptions.builder().width(100).build())));
        Set<String> ids = new HashSet<>();
        results.forEach(r -> ids.add(r.getId()));
        assertEquals(Set.of("one", "two"), ids);
        assertEquals("/v1/resize", stub.requests().get(0).path);
        assertEquals("100", stub.requests().get(0).fields.get("width"));
    }

    @Test
    void processManyRetriesFiveTimesAndKeepsTheKey() {
        stub.scenario("flaky:5:503");
        List<ManyResult> results = drain(client().processMany(paths(1), ManyOptions.optimize(ProcessOptions.none())));
        assertTrue(results.get(0).isOk());
        Set<String> keys = new HashSet<>();
        stub.requests().forEach(r -> keys.add(r.headers.get("idempotency-key")));
        assertEquals(6, stub.requests().size());
        assertEquals(1, keys.size());
    }

    @Test
    void closingTheStreamStopsTheRun() {
        stub.scenario("slow:200");
        ManyOptions two = ManyOptions.optimize(ProcessOptions.none()).concurrency(2);
        ManyStream stream = client().processMany(paths(1000), two);
        assertTrue(stream.next().isOk());
        stream.close();
        int after = stub.requests().size();
        assertTrue(after < 20, "requests after the first result: " + after);
        // Requests that were already on their way may still arrive; let them end before the next test.
        try {
            Thread.sleep(600);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        int settled = stub.requests().size();
        try {
            Thread.sleep(400);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        assertEquals(settled, stub.requests().size(), "no request starts after close");
    }

    @Test
    void closingTheStreamCancelsTheRetriesThatWait() throws InterruptedException {
        stub.scenario("flaky:99:503");
        ManyStream stream = client().processMany(paths(2), webp().concurrency(2));
        awaitARequest();
        stream.close();
        Thread.sleep(300);
        int settled = stub.requests().size();
        Thread.sleep(1500);
        assertEquals(settled, stub.requests().size(), "a retry ran after close");
    }

    @Test
    void aWrongValueIsRefusedBeforeTheInputIsRead() {
        Iterator<ManyInput> unread = new Iterator<ManyInput>() {
            @Override
            public boolean hasNext() {
                throw new AssertionError("the input was read");
            }

            @Override
            public ManyInput next() {
                throw new AssertionError("the input was read");
            }
        };
        ManyOptions wrong = ManyOptions.optimize(ProcessOptions.builder().quality(500).build());
        assertThrows(ShrinkeeApiException.class, () -> client().processMany(unread, wrong));
    }

    @Test
    void processManyChecksItsArguments() {
        assertThrows(IllegalArgumentException.class, () -> ManyOptions.optimize(ProcessOptions.none()).concurrency(17));
        assertThrows(IllegalArgumentException.class, () -> ManyOptions.optimize(ProcessOptions.none()).concurrency(0));
        assertThrows(ShrinkeeApiException.class, () -> client().processMany(paths(1),
                ManyOptions.optimize(ProcessOptions.builder().quality(0).build())));
    }

    @Test
    void theAnswerBytesAreExactlyTheServersBytes() {
        ImageResult result = client().process(FIXTURE);
        assertArrayEquals("RIFF....WEBPstub-image-bytes".getBytes(StandardCharsets.ISO_8859_1), result.getData());
    }
}
