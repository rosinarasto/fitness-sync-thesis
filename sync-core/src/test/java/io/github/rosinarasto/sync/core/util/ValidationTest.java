package io.github.rosinarasto.sync.core.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ValidationTest {

    @Test
    void validateAthleteId_rejectsNullAndNonPositiveValues() {
        assertThrows(IllegalArgumentException.class, () -> Validation.validateAthleteId(null));
        assertThrows(IllegalArgumentException.class, () -> Validation.validateAthleteId(0L));
        assertThrows(IllegalArgumentException.class, () -> Validation.validateAthleteId(-1L));
    }

    @Test
    void validateAthleteId_acceptsPositiveValue() {
        assertDoesNotThrow(() -> Validation.validateAthleteId(1L));
    }
}
