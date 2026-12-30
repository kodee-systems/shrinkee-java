package com.shrinkee;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The form fields of the options, checked before anything is sent. */
final class Fields {
    private static final List<String> FORMATS = List.of("webp", "avif", "jpeg", "png", "jxl");
    private static final List<String> RESIZE_MODES = List.of("fit", "cover", "contain", "inside", "outside");

    private Fields() {
    }

    static Map<String, String> optimize(ProcessOptions options) {
        assertFormat(options.format);
        assertQuality(options.quality);
        assertPositive(options.maxWidth, "maxWidth");
        assertPositive(options.maxHeight, "maxHeight");
        Map<String, String> fields = new LinkedHashMap<>();
        put(fields, "format", options.format);
        put(fields, "quality", options.quality);
        put(fields, "max_width", options.maxWidth);
        put(fields, "max_height", options.maxHeight);
        return fields;
    }

    static Map<String, String> resize(ResizeOptions options) {
        if (options.width == null && options.height == null) {
            throw Failures.invalid("resize requires width or height");
        }
        assertPositive(options.width, "width");
        assertPositive(options.height, "height");
        if (options.resizeMode != null && !RESIZE_MODES.contains(options.resizeMode)) {
            throw Failures.invalid("resizeMode must be fit, cover, contain, inside or outside");
        }
        assertFormat(options.format);
        assertQuality(options.quality);
        Map<String, String> fields = new LinkedHashMap<>();
        put(fields, "width", options.width);
        put(fields, "height", options.height);
        put(fields, "resize_mode", options.resizeMode);
        put(fields, "format", options.format);
        put(fields, "quality", options.quality);
        return fields;
    }

    private static void put(Map<String, String> fields, String name, Object value) {
        if (value != null) {
            fields.put(name, String.valueOf(value));
        }
    }

    private static void assertFormat(String format) {
        if (format != null && !FORMATS.contains(format)) {
            throw Failures.invalid("format must be webp, avif, jpeg, png or jxl");
        }
    }

    private static void assertQuality(Integer quality) {
        if (quality != null && (quality < 1 || quality > 100)) {
            throw Failures.invalid("quality must be an integer from 1 to 100");
        }
    }

    private static void assertPositive(Integer value, String label) {
        if (value != null && value < 1) {
            throw Failures.invalid(label + " must be a positive integer");
        }
    }
}
