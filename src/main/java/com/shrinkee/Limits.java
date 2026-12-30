package com.shrinkee;

/** Caps shared with the API. */
public final class Limits {
    /** The largest file the API takes: 50 MiB. */
    public static final long MAX_FILE_BYTES = 50L * 1024 * 1024;

    /** The longest side of an image, in pixels. */
    public static final int MAX_DIMENSION = 16384;

    /** The quality the API uses when none is given. */
    public static final int DEFAULT_QUALITY = 75;

    /** How many requests {@code processMany} runs at once when you do not say. */
    public static final int DEFAULT_CONCURRENCY = 4;

    /** The most requests {@code processMany} runs at once. */
    public static final int MAX_CONCURRENCY = 16;

    private Limits() {
    }
}
