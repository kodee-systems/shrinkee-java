package com.shrinkee;

import java.util.Optional;

/** One file from {@code processMany}, in completion order. */
public final class ManyResult {
    private final String id;
    private final ImageResult result;
    private final ShrinkeeApiException error;

    ManyResult(String id, ImageResult result, ShrinkeeApiException error) {
        this.id = id;
        this.result = result;
        this.error = error;
    }

    /**
     * The id of the input: its path, or the id you gave.
     *
     * @return the id
     */
    public String getId() {
        return id;
    }

    /**
     * Whether this file was processed.
     *
     * @return true when {@link #getResult()} is present
     */
    public boolean isOk() {
        return result != null;
    }

    /**
     * The image, when the file was processed.
     *
     * @return the result, or empty
     */
    public Optional<ImageResult> getResult() {
        return Optional.ofNullable(result);
    }

    /**
     * The failure, when it was not.
     *
     * @return the error, or empty
     */
    public Optional<ShrinkeeApiException> getError() {
        return Optional.ofNullable(error);
    }
}
