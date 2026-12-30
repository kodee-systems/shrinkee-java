package com.shrinkee;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Builds and sends the requests to the API, with the key. */
final class Transport {
    private final String apiKey;
    final String baseUrl;
    private final Duration timeout;
    private final HttpClient http;

    Transport(String apiKey, String baseUrl, Duration timeout, HttpClient http) {
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
        this.timeout = timeout;
        this.http = http;
    }

    void requireKey() {
        if (apiKey.isEmpty()) {
            throw new ShrinkeeApiException("API key is required", "MISSING_API_KEY", 401);
        }
    }

    HttpRequest get(String path) {
        return request(path).GET().build();
    }

    HttpRequest post(String path, Multipart body, String idempotencyKey) {
        return request(path)
                .header("Idempotency-Key", idempotencyKey)
                .header("Content-Type", body.contentType())
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.body))
                .build();
    }

    /** One attempt. Cancelling the future, or the time limit, ends the transfer itself. */
    CompletableFuture<HttpResponse<byte[]>> send(HttpRequest request) {
        AbortableBody body = new AbortableBody();
        CompletableFuture<HttpResponse<byte[]>> sent = http.sendAsync(request, body);
        // A future of its own: the one of sendAsync reports a timeout while the answer is still arriving.
        CompletableFuture<HttpResponse<byte[]>> limited = new CompletableFuture<>();
        sent.whenComplete((response, failure) -> {
            if (failure == null) {
                limited.complete(response);
            } else {
                limited.completeExceptionally(failure);
            }
        });
        limited.orTimeout(timeout.toMillis(), TimeUnit.MILLISECONDS).whenComplete((response, failure) -> {
            if (failure != null) {
                sent.cancel(true);
                body.abort();
            }
        });
        return limited;
    }

    /** The caller's key after a length check, or a new UUID. */
    static String idempotencyKey(String explicit) {
        if (explicit == null) {
            return UUID.randomUUID().toString();
        }
        if (explicit.length() < 8 || explicit.length() > 128) {
            throw new ShrinkeeApiException(
                    "Idempotency-Key must be 8–128 characters", "INVALID_IDEMPOTENCY_KEY", 400);
        }
        return explicit;
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(timeout)
                .header("Authorization", "Bearer " + apiKey)
                .header("User-Agent", "shrinkee-java/" + ShrinkeeClient.VERSION);
    }
}
