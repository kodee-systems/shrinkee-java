package com.shrinkee;

import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Reads the responses of the API. */
final class Answers {
    private static final Pattern SECONDS = Pattern.compile("[0-9]+");

    private Answers() {
    }

    static Whoami whoami(HttpResponse<byte[]> response) {
        Object parsed;
        try {
            parsed = Json.parse(new String(response.body(), StandardCharsets.UTF_8));
        } catch (Json.ParseException e) {
            parsed = null;
        }
        if (!(parsed instanceof Map)) {
            throw new ShrinkeeApiException(
                    "whoami response was not JSON",
                    "INVALID_RESPONSE",
                    response.statusCode(),
                    null,
                    null,
                    response.headers().firstValue("x-request-id").orElse(null),
                    null);
        }
        Map<?, ?> payload = (Map<?, ?>) parsed;
        String workspaceId = text(payload, "workspaceId");
        String workspaceName = text(payload, "workspaceName");
        return new Whoami(
                text(payload, "userId"),
                text(payload, "apiKeyId"),
                text(payload, "accountId"),
                text(payload, "organization"),
                workspaceId,
                workspaceName.isEmpty() ? workspaceId : workspaceName);
    }

    private static String text(Map<?, ?> payload, String name) {
        Object value = payload.get(name);
        return value instanceof String ? (String) value : "";
    }

    static ImageResult image(HttpResponse<byte[]> response) {
        String type = response.headers().firstValue("content-type").orElse("");
        int semicolon = type.indexOf(';');
        type = (semicolon >= 0 ? type.substring(0, semicolon) : type).trim();
        String kept = response.headers().firstValue("x-shrinkee-result").orElse("");
        return new ImageResult(
                response.body(),
                type.isEmpty() ? "application/octet-stream" : type,
                response.headers().firstValue("x-request-id").orElse(null),
                kept.trim().toLowerCase(Locale.ROOT).equals("original-kept"));
    }

    /** The message for an answer that is not the API's own JSON (a proxy or firewall page): its first words. */
    private static String unreadableAnswer(int status, byte[] body) {
        String words = new String(body, 0, Math.min(body.length, 2000), StandardCharsets.UTF_8)
                .replaceAll("<[^>]*>", " ")
                .replaceAll("\\s+", " ")
                .trim();
        if (words.length() > 120) {
            words = words.substring(0, 120);
        }
        return words.isEmpty() ? "HTTP " + status : "HTTP " + status + ": " + words;
    }

    static ShrinkeeApiException error(HttpResponse<byte[]> response) {
        String code = "HTTP_ERROR";
        String message = unreadableAnswer(response.statusCode(), response.body());
        Map<String, Object> details = new LinkedHashMap<>();
        try {
            Object parsed = Json.parse(new String(response.body(), StandardCharsets.UTF_8));
            if (parsed instanceof Map && ((Map<?, ?>) parsed).get("error") instanceof Map) {
                Map<?, ?> envelope = (Map<?, ?>) ((Map<?, ?>) parsed).get("error");
                if (envelope.get("code") instanceof String) {
                    code = (String) envelope.get("code");
                }
                if (envelope.get("message") instanceof String) {
                    message = (String) envelope.get("message");
                }
                if (envelope.get("details") instanceof Map) {
                    for (Map.Entry<?, ?> entry : ((Map<?, ?>) envelope.get("details")).entrySet()) {
                        details.put(String.valueOf(entry.getKey()), entry.getValue());
                    }
                }
            }
        } catch (Json.ParseException ignored) {
            // The body was not JSON: the status line is the message.
        }
        return new ShrinkeeApiException(
                message,
                code,
                response.statusCode(),
                details,
                retryAfter(response.headers().firstValue("retry-after").orElse(null)),
                response.headers().firstValue("x-request-id").orElse(null),
                null);
    }

    /** Seconds from a {@code Retry-After} header, which is a number of seconds or an HTTP date. */
    static Double retryAfter(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        if (text.isEmpty()) {
            return null;
        }
        if (SECONDS.matcher(text).matches()) {
            return Double.valueOf(text);
        }
        try {
            OffsetDateTime at = OffsetDateTime.parse(text, DateTimeFormatter.RFC_1123_DATE_TIME);
            double seconds = (at.toInstant().toEpochMilli() - System.currentTimeMillis()) / 1000.0;
            return Math.max(0.0, seconds);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static double retryDelay(int status, Double retryAfter, int attempt) {
        if (retryAfter != null && (status == 429 || status == 503)) {
            return retryAfter;
        }
        return 0.2 * Math.pow(2, attempt);
    }
}
