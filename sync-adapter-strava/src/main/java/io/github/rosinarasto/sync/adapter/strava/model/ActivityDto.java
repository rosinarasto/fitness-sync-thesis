package io.github.rosinarasto.sync.adapter.strava.model;

import java.time.LocalDateTime;

/**
 * Data transfer object (DTO) for activity.
 */
public record ActivityDto(
        String stravaId,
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
