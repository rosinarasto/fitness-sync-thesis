package io.github.rosinarasto.sync.adapter.strava.model.dto;

import java.time.Instant;
import java.time.LocalDateTime;

/**
 * Data transfer object (DTO) for activity.
 */
public record StravaActivityDto(
        String stravaId,
        Instant startDate,
        LocalDateTime startDateLocal,
        Double calories,
        Double distance,
        Double totalElevationGain,
        Double maxSpeed,
        Double averageSpeed,
        Double elapsedTime,
        String sportType
) {
}
