package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaTokenValidator;
import org.springframework.stereotype.Service;

/**
 * Encapsulates persistence-backed lookups around Strava tokens.
 */
@Service
public class StravaTokenLookupService {

    private final StravaTokenRepository stravaTokenRepository;
    private final StravaTokenValidator stravaTokenValidator;

    public StravaTokenLookupService(
            StravaTokenRepository stravaTokenRepository,
            StravaTokenValidator stravaTokenValidator
    ) {
        this.stravaTokenRepository = stravaTokenRepository;
        this.stravaTokenValidator = stravaTokenValidator;
    }

    /**
     * Validates the athlete ID and asserts a corresponding token exists in the database.
     *
     * @param athleteId athlete identifier
     */
    public void assertAthleteExists(Long athleteId) {
        stravaTokenValidator.validateAthleteId(athleteId);
        if (!stravaTokenRepository.existsById(athleteId)) {
            throw new IllegalArgumentException("Athlete ID does not exist in Strava tokens.");
        }
    }
}
