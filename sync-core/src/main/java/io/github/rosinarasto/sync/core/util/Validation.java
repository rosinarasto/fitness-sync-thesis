package io.github.rosinarasto.sync.core.util;

public final class Validation {

    private Validation() {
    }

    public static void requirePositive(long value, String message) {
        if (value <= 0) {
            throw new IllegalArgumentException(message);
        }
    }

    public static <T> void requireNonNull(T value, String message) {
        if (value == null) {
            throw new IllegalArgumentException(message);
        }
    }
}