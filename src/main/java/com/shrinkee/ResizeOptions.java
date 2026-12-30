package com.shrinkee;

/** Options of {@code resize}. Give {@code width}, {@code height} or both. The image is never enlarged. */
public final class ResizeOptions {
    final Integer width;
    final Integer height;
    final String resizeMode;
    final String format;
    final Integer quality;
    final String idempotencyKey;

    private ResizeOptions(Builder b) {
        this.width = b.width;
        this.height = b.height;
        this.resizeMode = b.resizeMode;
        this.format = b.format;
        this.quality = b.quality;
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

    /** Builds {@link ResizeOptions}. */
    public static final class Builder {
        private Integer width;
        private Integer height;
        private String resizeMode;
        private String format;
        private Integer quality;
        private String idempotencyKey;

        private Builder() {
        }

        /**
         * The width in pixels.
         *
         * @param width the value
         * @return this builder
         */
        public Builder width(int width) {
            this.width = width;
            return this;
        }

        /**
         * The height in pixels.
         *
         * @param height the value
         * @return this builder
         */
        public Builder height(int height) {
            this.height = height;
            return this;
        }

        /**
         * {@code fit}, {@code cover}, {@code contain}, {@code inside} or {@code outside}.
         *
         * @param resizeMode the value
         * @return this builder
         */
        public Builder resizeMode(String resizeMode) {
            this.resizeMode = resizeMode;
            return this;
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
        public ResizeOptions build() {
            return new ResizeOptions(this);
        }
    }
}
