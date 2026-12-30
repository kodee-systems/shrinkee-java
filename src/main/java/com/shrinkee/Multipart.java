package com.shrinkee;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Map;

/** Builds a {@code multipart/form-data} body: text fields, then one file named {@code file}. */
final class Multipart {
    private static final SecureRandom RANDOM = new SecureRandom();

    final String boundary;
    final byte[] body;

    private Multipart(String boundary, byte[] body) {
        this.boundary = boundary;
        this.body = body;
    }

    String contentType() {
        return "multipart/form-data; boundary=" + boundary;
    }

    static Multipart of(Map<String, String> fields, String filename, byte[] data) {
        byte[] nonce = new byte[12];
        RANDOM.nextBytes(nonce);
        StringBuilder hex = new StringBuilder();
        for (byte b : nonce) {
            hex.append(String.format("%02x", b));
        }
        String boundary = "----ShrinkeeBoundary" + hex;
        ByteArrayOutputStream out = new ByteArrayOutputStream(data.length + 1024);
        for (Map.Entry<String, String> field : fields.entrySet()) {
            write(out, "--" + boundary + "\r\n");
            write(out, "Content-Disposition: form-data; name=\"" + quote(field.getKey()) + "\"\r\n\r\n");
            write(out, field.getValue());
            write(out, "\r\n");
        }
        write(out, "--" + boundary + "\r\n");
        write(out, "Content-Disposition: form-data; name=\"file\"; filename=\"" + quote(filename) + "\"\r\n");
        write(out, "Content-Type: application/octet-stream\r\n\r\n");
        out.write(data, 0, data.length);
        write(out, "\r\n--" + boundary + "--\r\n");
        return new Multipart(boundary, out.toByteArray());
    }

    /** The way browsers write a name in a header: a quote and a line break become percent codes. */
    static String quote(String name) {
        return name.replace("\"", "%22").replace("\r", "%0D").replace("\n", "%0A");
    }

    private static void write(ByteArrayOutputStream out, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        out.write(bytes, 0, bytes.length);
    }
}
