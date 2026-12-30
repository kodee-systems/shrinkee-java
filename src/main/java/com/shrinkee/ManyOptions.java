package com.shrinkee;

/** Options of {@code processMany}: what to do with every image, and how many run at once. */
public final class ManyOptions {
    final boolean resize;
    final int concurrency;
    final ProcessOptions process;
    final ResizeOptions resizeOptions;

    private ManyOptions(boolean resize, int concurrency, ProcessOptions process, ResizeOptions resizeOptions) {
        this.resize = resize;
        this.concurrency = concurrency;
        this.process = process;
        this.resizeOptions = resizeOptions;
    }

    /**
     * Optimize every image ({@code POST /v1/optimize}), four at a time.
     *
     * @param options what to do with each image; the idempotency key is ignored, each image gets its own
     * @return the options
     */
    public static ManyOptions optimize(ProcessOptions options) {
        return new ManyOptions(false, Limits.DEFAULT_CONCURRENCY, options, null);
    }

    /**
     * Resize every image ({@code POST /v1/resize}), four at a time.
     *
     * @param options what to do with each image; the idempotency key is ignored, each image gets its own
     * @return the options
     */
    public static ManyOptions resize(ResizeOptions options) {
        return new ManyOptions(true, Limits.DEFAULT_CONCURRENCY, null, options);
    }

    /**
     * At most this many requests at once.
     *
     * @param concurrency 1 to 16
     * @return new options with that concurrency
     */
    public ManyOptions concurrency(int concurrency) {
        if (concurrency < 1 || concurrency > Limits.MAX_CONCURRENCY) {
            throw new IllegalArgumentException("concurrency must be an integer from 1 to 16");
        }
        return new ManyOptions(resize, concurrency, process, resizeOptions);
    }
}
