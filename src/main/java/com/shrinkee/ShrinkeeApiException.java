package com.shrinkee;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;

/**
 * One failed call, or one file inside {@code processMany}.
 *
 * <p>{@link #getCode()}, the message and {@link #getDetails()} come from the JSON error envelope.
 * {@link #getStatus()} is the HTTP status, 0 when the network failed.
 */
public final class ShrinkeeApiException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** The error code of the envelope. */
    private final String code;
    /** The HTTP status, 0 for a network failure. */
    private final int status;
    private final transient Map<String, Object> details;
    /** The delay the API asked for, in seconds. */
    private final Double retryAfterSeconds;
    /** The request id header. */
    private final String requestId;

    ShrinkeeApiException(String message, String code, int status) {
        this(message, code, status, Collections.emptyMap(), null, null, null);
    }

    ShrinkeeApiException(
            String message,
            String code,
            int status,
            Map<String, Object> details,
            Double retryAfterSeconds,
            String requestId,
            Throwable cause) {
        super(message, cause);
        this.code = code;
        this.status = status;
        this.details = details == null ? Collections.emptyMap() : Collections.unmodifiableMap(details);
        this.retryAfterSeconds = retryAfterSeconds;
        this.requestId = requestId;
    }

    /**
     * The error code from the envelope, for example {@code E_AUTH_INVALID_API_KEY}.
     *
     * @return the code
     */
    public String getCode() {
        return code;
    }

    /**
     * The HTTP status, or 0 when the network failed.
     *
     * @return the status
     */
    public int getStatus() {
        return status;
    }

    /**
     * The {@code details} object of the envelope.
     *
     * @return the details, never null
     */
    public Map<String, Object> getDetails() {
        return details;
    }

    /**
     * The {@code Retry-After} value in seconds, when the API sent one.
     *
     * @return the seconds, or empty
     */
    public Optional<Double> getRetryAfterSeconds() {
        return Optional.ofNullable(retryAfterSeconds);
    }

    /**
     * The {@code X-Request-Id} header, when the API sent one.
     *
     * @return the request id, or empty
     */
    public Optional<String> getRequestId() {
        return Optional.ofNullable(requestId);
    }

    /**
     * The link to the page that explains this error, when the API sent one.
     *
     * @return the link, or empty
     */
    public Optional<String> getDocsUrl() {
        Object url = details.get("docs_url");
        return url instanceof String ? Optional.of((String) url) : Optional.empty();
    }
}
