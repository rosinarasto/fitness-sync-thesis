package io.github.rosinarasto.sync.adapter.strava.service.validator;

import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StravaTokenValidatorTest {

    private final StravaTokenValidator validator = new StravaTokenValidator();

    @Test
    void validateAthleteId_rejectsNullOrNonPositive() {
        assertThrows(IllegalArgumentException.class, () -> validator.validateAthleteId(null));
        assertThrows(IllegalArgumentException.class, () -> validator.validateAthleteId(0L));
        assertThrows(IllegalArgumentException.class, () -> validator.validateAthleteId(-1L));
    }

    @Test
    void validateAccessToken_requiresText() {
        assertThrows(IllegalArgumentException.class, () -> validator.validateAccessToken(null));
        assertThrows(IllegalArgumentException.class, () -> validator.validateAccessToken(""));
        assertThrows(IllegalArgumentException.class, () -> validator.validateAccessToken("   "));
        assertDoesNotThrow(() -> validator.validateAccessToken("token"));
    }

    @Test
    void validateTokenEntity_requiresEntityAndAccessTokenText() {
        assertThrows(IllegalArgumentException.class, () -> validator.validateTokenEntity(null));

        var tokenMissingAccess = new StravaTokenEntity(1L, null, "refresh", Instant.EPOCH);
        assertThrows(IllegalArgumentException.class, () -> validator.validateTokenEntity(tokenMissingAccess));

        var ok = new StravaTokenEntity(1L, "access", "refresh", Instant.EPOCH);
        assertDoesNotThrow(() -> validator.validateTokenEntity(ok));
    }
}
