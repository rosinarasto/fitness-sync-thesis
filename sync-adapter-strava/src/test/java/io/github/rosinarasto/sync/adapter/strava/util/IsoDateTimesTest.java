package io.github.rosinarasto.sync.adapter.strava.util;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class IsoDateTimesTest {

    @Test
    void parseInstantOrNull_returnsNullOnBlankOrInvalid() {
        assertNull(IsoDateTimes.parseInstantOrNull(null));
        assertNull(IsoDateTimes.parseInstantOrNull(""));
        assertNull(IsoDateTimes.parseInstantOrNull("  "));
        assertNull(IsoDateTimes.parseInstantOrNull("not-a-date"));
    }

    @Test
    void parseInstantOrNull_parsesZuluInstant() {
        assertEquals(
                Instant.parse("2020-01-01T10:15:30Z"),
                IsoDateTimes.parseInstantOrNull("2020-01-01T10:15:30Z")
        );
    }

    @Test
    void parseLocalDateTimeOrNull_parsesOffsetDateTime() {
        assertEquals(
                LocalDateTime.of(2020, 1, 1, 10, 15, 30),
                IsoDateTimes.parseLocalDateTimeOrNull("2020-01-01T10:15:30Z")
        );

        assertEquals(
                LocalDateTime.of(2020, 1, 1, 10, 15, 30),
                IsoDateTimes.parseLocalDateTimeOrNull("2020-01-01T10:15:30+00:00")
        );

        assertEquals(
                LocalDateTime.of(2020, 1, 1, 10, 15, 30),
                IsoDateTimes.parseLocalDateTimeOrNull("2020-01-01T10:15:30+01:00")
        );
    }

    @Test
    void parseLocalDateTimeOrNull_parsesLocalDateTimeWhenNoOffset() {
        assertEquals(
                LocalDateTime.of(2020, 1, 1, 10, 15, 30),
                IsoDateTimes.parseLocalDateTimeOrNull("2020-01-01T10:15:30")
        );
    }

    @Test
    void parseLocalDateTimeOrNull_returnsNullOnBlankOrInvalid() {
        assertNull(IsoDateTimes.parseLocalDateTimeOrNull(null));
        assertNull(IsoDateTimes.parseLocalDateTimeOrNull(""));
        assertNull(IsoDateTimes.parseLocalDateTimeOrNull("  "));
        assertNull(IsoDateTimes.parseLocalDateTimeOrNull("not-a-date"));
    }
}
