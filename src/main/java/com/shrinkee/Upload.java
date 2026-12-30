package com.shrinkee;

import java.io.IOException;

/** The bytes and the file name of one image, read before the first attempt. */
final class Upload {
    final byte[] data;
    final String filename;

    private Upload(byte[] data, String filename) {
        this.data = data;
        this.filename = filename;
    }

    /** With {@code limited}, a file over 50 MiB is refused before it is loaded into memory. */
    static Upload read(Input file, boolean limited) {
        try {
            if (limited) {
                assertSize(file.knownSize());
            }
            byte[] data = file.read(limited ? Limits.MAX_FILE_BYTES : -1);
            if (limited) {
                assertSize(data.length);
            }
            if (data.length == 0) {
                throw Failures.invalid("the file is empty");
            }
            return new Upload(data, file.filename());
        } catch (IOException e) {
            throw Failures.unreadable(e);
        }
    }

    private static void assertSize(long size) {
        if (size > Limits.MAX_FILE_BYTES) {
            throw Failures.tooLarge(size);
        }
    }
}
