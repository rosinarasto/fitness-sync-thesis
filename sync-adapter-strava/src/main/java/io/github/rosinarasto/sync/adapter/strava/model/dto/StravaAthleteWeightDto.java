package io.github.rosinarasto.sync.adapter.strava.model.dto;

import java.time.LocalDate;

/**
 * Data transfer object (DTO) for strava athlete weight.
 */
public record StravaAthleteWeightDto(
        String athleteId,
        Double weight,
        LocalDate date
) {
}
