package io.github.rosinarasto.sync.adapter.strava.service.validator;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StravaRequestValidatorTest {

    private final StravaRequestValidator validator = new StravaRequestValidator();

    @Test
    void validateDays_acceptsPositive() {
        assertDoesNotThrow(() -> validator.validateDays(1));
    }

    @Test
    void validateDays_rejectsNonPositive() {
        assertThrows(IllegalArgumentException.class, () -> validator.validateDays(0));
        assertThrows(IllegalArgumentException.class, () -> validator.validateDays(-1));
    }

    @Test
    void validatePageNumber_rejectsNonPositive() {
        assertThrows(IllegalArgumentException.class, () -> validator.validatePageNumber(0));
        assertThrows(IllegalArgumentException.class, () -> validator.validatePageNumber(-1));
    }

    @Test
    void validateActivityId_rejectsNullAndNonPositive() {
        assertThrows(IllegalArgumentException.class, () -> validator.validateActivityId(null));
        assertThrows(IllegalArgumentException.class, () -> validator.validateActivityId(0L));
        assertThrows(IllegalArgumentException.class, () -> validator.validateActivityId(-1L));
    }
}
