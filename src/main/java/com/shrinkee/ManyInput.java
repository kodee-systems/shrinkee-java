package com.shrinkee;

import java.nio.file.Path;
import java.util.Objects;

/** One input of {@code processMany} with the id its result comes back under. */
public final class ManyInput {
    private final String id;
    private final Input input;

    private ManyInput(String id, Input input) {
        this.id = id;
        this.input = input;
    }

    /**
     * An input with an id of your choice.
     *
     * @param id the id the result comes back under
     * @param input the image
     * @return the input
     */
    public static ManyInput of(String id, Input input) {
        return new ManyInput(Objects.requireNonNull(id, "id"), Objects.requireNonNull(input, "input"));
    }

    /**
     * A file; the id is its path.
     *
     * @param path the file
     * @return the input
     */
    public static ManyInput of(Path path) {
        return new ManyInput(path.toString(), Input.path(path));
    }

    String id() {
        return id;
    }

    Input input() {
        return input;
    }
}
