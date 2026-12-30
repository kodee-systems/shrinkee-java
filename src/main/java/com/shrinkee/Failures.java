package com.shrinkee;

import java.net.http.HttpTimeoutException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;

/** The exceptions that the SDK raises itself, without an answer of the API. */
final class Failures {
    private Failures() {
    }

    static ShrinkeeApiException invalid(String message) {
        return new ShrinkeeApiException(message, "INVALID_REQUEST", 400);
    }

    static ShrinkeeApiException unreadable(Exception cause) {
        return new ShrinkeeApiException(
                "File could not be read: " + cause.getMessage(), "INVALID_REQUEST", 400, null, null, null, cause);
    }

    static ShrinkeeApiException tooLarge(long size) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("limit_bytes", Limits.MAX_FILE_BYTES);
        details.put("size_bytes", size);
        details.put("local", Boolean.TRUE);
        return new ShrinkeeApiException("File exceeds 50 MiB", "HTTP_LIMIT_EXCEEDED", 413, details, null, null, null);
    }

    static ShrinkeeApiException network(Throwable failure) {
        Throwable cause = unwrap(failure);
        if (cause instanceof ShrinkeeApiException) {
            return (ShrinkeeApiException) cause;
        }
        String message = cause.getMessage();
        if (cause instanceof TimeoutException || cause instanceof HttpTimeoutException) {
            message = "The request timed out";
        } else if (message == null || message.isEmpty()) {
            message = "Network request failed";
        }
        return new ShrinkeeApiException(message, "NETWORK_ERROR", 0, null, null, null, cause);
    }

    /** The exception inside the wrappers that futures add. */
    static Throwable unwrap(Throwable failure) {
        Throwable cause = failure;
        while ((cause instanceof CompletionException || cause instanceof ExecutionException)
                && cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause;
    }
}
