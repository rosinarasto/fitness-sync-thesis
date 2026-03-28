package io.github.rosinarasto.sync.adapter.strava.service.validator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StravaRequestValidatorTest {

    private final StravaRequestValidator validator = new StravaRequestValidator();

    @Test
    void validateLookBackWindow_acceptsPositive() {
        assertDoesNotThrow(() -> validator.validateLookBackWindow(Duration.ofSeconds(1)));
    }

    @Test
    void validateLookBackWindow_rejectsNullAndNonPositive() {
        assertThrows(IllegalArgumentException.class, () -> validator.validateLookBackWindow(null));
        assertThrows(IllegalArgumentException.class, () -> validator.validateLookBackWindow(Duration.ZERO));
        assertThrows(IllegalArgumentException.class, () -> validator.validateLookBackWindow(Duration.ofSeconds(-1)));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void validatePageNumber_rejectsNonPositive(int page) {
        assertThrows(IllegalArgumentException.class, () -> validator.validatePageNumber(page));
    }

    @Test
    void validateActivityId_rejectsNullAndNonPositive() {
        assertThrows(IllegalArgumentException.class, () -> validator.validateActivityId(null));
        assertThrows(IllegalArgumentException.class, () -> validator.validateActivityId(0L));
        assertThrows(IllegalArgumentException.class, () -> validator.validateActivityId(-1L));
    }
}
