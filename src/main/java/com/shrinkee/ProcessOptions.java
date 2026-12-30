package com.shrinkee;

/** Options of {@code process} and {@code optimize}. Everything is optional; what you leave out is not sent. */
public final class ProcessOptions {
    final String format;
    final Integer quality;
    final Integer maxWidth;
    final Integer maxHeight;
    final String idempotencyKey;

    private ProcessOptions(Builder b) {
        this.format = b.format;
        this.quality = b.quality;
        this.maxWidth = b.maxWidth;
        this.maxHeight = b.maxHeight;
        this.idempotencyKey = b.idempotencyKey;
    }

    /**
     * A new builder.
     *
     * @return the builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * No options at all.
     *
     * @return empty options
     */
    public static ProcessOptions none() {
        return new Builder().build();
    }

    /** Builds {@link ProcessOptions}. */
    public static final class Builder {
        private String format;
        private Integer quality;
        private Integer maxWidth;
        private Integer maxHeight;
        private String idempotencyKey;

        private Builder() {
        }

        /**
         * {@code webp}, {@code avif}, {@code jpeg}, {@code png} or {@code jxl}. Omit it to keep the input format.
         *
         * @param format the value
         * @return this builder
         */
        public Builder format(String format) {
            this.format = format;
            return this;
        }

        /**
         * 1 to 100. Omit it and the API uses 75.
         *
         * @param quality the value
         * @return this builder
         */
        public Builder quality(int quality) {
            this.quality = quality;
            return this;
        }

        /**
         * The longest width of the result in pixels; the image is never enlarged.
         *
         * @param maxWidth the value
         * @return this builder
         */
        public Builder maxWidth(int maxWidth) {
            this.maxWidth = maxWidth;
            return this;
        }

        /**
         * The longest height of the result in pixels; the image is never enlarged.
         *
         * @param maxHeight the value
         * @return this builder
         */
        public Builder maxHeight(int maxHeight) {
            this.maxHeight = maxHeight;
            return this;
        }

        /**
         * 8 to 128 characters. When omitted, the client makes a UUID and keeps it across retries.
         *
         * @param idempotencyKey the value
         * @return this builder
         */
        public Builder idempotencyKey(String idempotencyKey) {
            this.idempotencyKey = idempotencyKey;
            return this;
        }

        /**
         * Builds the options.
         *
         * @return the options
         */
        public ProcessOptions build() {
            return new ProcessOptions(this);
        }
    }
}
