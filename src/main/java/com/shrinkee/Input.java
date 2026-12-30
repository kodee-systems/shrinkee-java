package com.shrinkee;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/** One image to send: a file, bytes in memory, or a stream. */
public abstract class Input {
    /** For the classes of this package only. */
    Input() {
    }

    /**
     * A file on disk. The file name of the path is the name that is sent.
     *
     * @param path the file
     * @return the input
     */
    public static Input path(Path path) {
        Objects.requireNonNull(path, "path");
        return new PathInput(path);
    }

    /**
     * Image bytes in memory.
     *
     * @param data the bytes
     * @param filename the name to send
     * @return the input
     */
    public static Input bytes(byte[] data, String filename) {
        Objects.requireNonNull(data, "data");
        return new BytesInput(data, filename == null || filename.isEmpty() ? "image" : filename);
    }

    /**
     * Image bytes in memory, sent under the name {@code image}.
     *
     * @param data the bytes
     * @return the input
     */
    public static Input bytes(byte[] data) {
        return bytes(data, "image");
    }

    /**
     * A stream. It is read once, to its end, and not closed.
     *
     * @param stream the stream
     * @param filename the name to send
     * @return the input
     */
    public static Input stream(InputStream stream, String filename) {
        Objects.requireNonNull(stream, "stream");
        return new StreamInput(stream, filename == null || filename.isEmpty() ? "image" : filename);
    }

    abstract String filename();

    /** Size in bytes when it is known without reading, else -1. */
    abstract long knownSize() throws IOException;

    /** Reads at most {@code limit + 1} bytes when {@code limit} is not negative. */
    abstract byte[] read(long limit) throws IOException;

    private static final class PathInput extends Input {
        private final Path path;

        PathInput(Path path) {
            this.path = path;
        }

        @Override
        String filename() {
            Path name = path.getFileName();
            return name == null ? "image" : name.toString();
        }

        @Override
        long knownSize() throws IOException {
            return Files.size(path);
        }

        @Override
        byte[] read(long limit) throws IOException {
            return Files.readAllBytes(path);
        }
    }

    private static final class BytesInput extends Input {
        private final byte[] data;
        private final String filename;

        BytesInput(byte[] data, String filename) {
            this.data = data;
            this.filename = filename;
        }

        @Override
        String filename() {
            return filename;
        }

        @Override
        long knownSize() {
            return data.length;
        }

        @Override
        byte[] read(long limit) {
            return data;
        }
    }

    private static final class StreamInput extends Input {
        private final InputStream stream;
        private final String filename;

        StreamInput(InputStream stream, String filename) {
            this.stream = stream;
            this.filename = filename;
        }

        @Override
        String filename() {
            return filename;
        }

        @Override
        long knownSize() {
            return -1;
        }

        @Override
        byte[] read(long limit) throws IOException {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[64 * 1024];
            long total = 0;
            int n;
            while ((n = stream.read(buffer)) != -1) {
                out.write(buffer, 0, n);
                total += n;
                if (limit >= 0 && total > limit) {
                    break;
                }
            }
            return out.toByteArray();
        }
    }
}
