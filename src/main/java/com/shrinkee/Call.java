package com.shrinkee;

import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * One image request with its retries. Cancelling {@link #result} cancels the attempt that is running and
 * starts no further one.
 */
final class Call {
    private final Transport transport;
    private final HttpRequest request;
    private final int retries;
    final CompletableFuture<ImageResult> result = new CompletableFuture<>();
    private volatile CompletableFuture<?> inflight;

    private Call(Transport transport, HttpRequest request, int retries) {
        this.transport = transport;
        this.request = request;
        this.retries = retries;
    }

    static CompletableFuture<ImageResult> start(Transport transport, HttpRequest request, int retries) {
        Call call = new Call(transport, request, retries);
        call.result.whenComplete((image, failure) -> call.cancelAttempt());
        call.attempt(0);
        return call.result;
    }

    private void cancelAttempt() {
        CompletableFuture<?> current = inflight;
        if (result.isCancelled() && current != null) {
            current.cancel(true);
        }
    }

    private void attempt(int attempt) {
        if (result.isDone()) {
            return;
        }
        CompletableFuture<HttpResponse<byte[]>> sent = transport.send(request);
        inflight = sent;
        // The result may have been cancelled while the attempt was being sent.
        cancelAttempt();
        sent.whenComplete((response, failure) -> {
            if (!result.isDone()) {
                if (failure != null) {
                    failed(failure, attempt);
                } else {
                    answered(response, attempt);
                }
            }
        });
    }

    private void failed(Throwable failure, int attempt) {
        if (Failures.unwrap(failure) instanceof CancellationException) {
            result.cancel(true);
        } else if (attempt < retries) {
            retryAfter(backoff(attempt), attempt);
        } else {
            result.completeExceptionally(Failures.network(failure));
        }
    }

    private void answered(HttpResponse<byte[]> response, int attempt) {
        if (response.statusCode() == 200) {
            result.complete(Answers.image(response));
            return;
        }
        ShrinkeeApiException error = Answers.error(response);
        if (attempt < retries && isTransient(error)) {
            retryAfter(error.getRetryAfterSeconds().orElse(backoff(attempt)), attempt);
        } else {
            result.completeExceptionally(error);
        }
    }

    /** The daily cap lifts at the next UTC day: waiting for it inside a call is pointless. */
    private static boolean isTransient(ShrinkeeApiException error) {
        int status = error.getStatus();
        return (status == 429 || status == 503) && !"DAILY_CAP_REACHED".equals(error.getCode());
    }

    private static double backoff(int attempt) {
        return 0.2 * Math.pow(2, attempt);
    }

    private void retryAfter(double seconds, int attempt) {
        long millis = Math.max(0L, Math.round(seconds * 1000));
        Runnable next = () -> attempt(attempt + 1);
        if (millis == 0) {
            next.run();
        } else {
            CompletableFuture.runAsync(next, CompletableFuture.delayedExecutor(millis, TimeUnit.MILLISECONDS));
        }
    }
}
