package io.github.rosinarasto.sync.adapter.strava.util;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;

/**
 * Parsing helpers for ISO-8601 date-time strings returned by Strava.
 */
public final class IsoDateTimes {

    private IsoDateTimes() {
    }

    /**
     * Parses an ISO-8601 instant string.
     *
     * @param value ISO-8601 string (e.g. {@code 2020-01-01T10:15:30Z})
     * @return parsed instant or {@code null} when the input is blank/invalid
     */
    public static Instant parseInstantOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        try {
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /**
     * Parses an ISO-8601 local date-time string.
     * <ul>
     *     <li>If an offset is present, the value is parsed as {@link OffsetDateTime} and converted to {@link LocalDateTime}.</li>
     *     <li>Otherwise, it is parsed as plain {@link LocalDateTime}.</li>
     * </ul>
     *
     * @param value ISO-8601 string (with or without offset)
     * @return parsed local date-time or {@code null} when the input is blank/invalid
     */
    public static LocalDateTime parseLocalDateTimeOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        try {
            // Prefer OffsetDateTime when the input carries an explicit offset/Z.
            return OffsetDateTime.parse(value).toLocalDateTime();
        } catch (DateTimeParseException ignored) {
            // Fallback: no offset present.
        }

        try {
            return LocalDateTime.parse(value);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
