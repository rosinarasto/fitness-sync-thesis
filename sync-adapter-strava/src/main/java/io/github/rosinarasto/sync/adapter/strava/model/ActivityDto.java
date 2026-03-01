package io.github.rosinarasto.sync.adapter.strava.model;

import java.time.Instant;

/**
 * Data transfer object (DTO) for activity.
 */
public record ActivityDto(
        String stravaId,
        Instant startDate,
        Double calories,
        Double distance,
        Double totalElevationGain,
        Double maxSpeed,
        Double averageSpeed,
        Double elapsedTime,
        String sportType
) {
}
