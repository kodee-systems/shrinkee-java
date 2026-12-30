package com.shrinkee;

import java.util.Optional;

/** Image bytes from one successful call. */
public final class ImageResult {
    private final byte[] data;
    private final String contentType;
    private final String requestId;
    private final boolean originalKept;

    ImageResult(byte[] data, String contentType, String requestId, boolean originalKept) {
        this.data = data;
        this.contentType = contentType;
        this.requestId = requestId;
        this.originalKept = originalKept;
    }

    /**
     * The image body. The array is shared, not copied.
     *
     * @return the bytes of the image
     */
    public byte[] getData() {
        return data;
    }

    /**
     * The response {@code Content-Type} without parameters.
     *
     * @return a media type such as {@code image/webp}
     */
    public String getContentType() {
        return contentType;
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
     * True when the bytes are the original file because no smaller result was possible. That image is not billed.
     *
     * @return whether the original came back
     */
    public boolean isOriginalKept() {
        return originalKept;
    }
}
