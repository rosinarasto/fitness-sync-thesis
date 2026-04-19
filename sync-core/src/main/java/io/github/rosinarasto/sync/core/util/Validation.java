package io.github.rosinarasto.sync.core.util;

public final class Validation {

    private static final String ATHLETE_ID_REQUIRED_MESSAGE = "Athlete ID must be provided.";
    private static final String ATHLETE_ID_POSITIVE_MESSAGE = "Athlete ID must be a positive number.";

    private Validation() {
    }

    public static void validateAthleteId(Long athleteId) {
        requireNonNull(athleteId, ATHLETE_ID_REQUIRED_MESSAGE);
        requirePositive(athleteId, ATHLETE_ID_POSITIVE_MESSAGE);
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
