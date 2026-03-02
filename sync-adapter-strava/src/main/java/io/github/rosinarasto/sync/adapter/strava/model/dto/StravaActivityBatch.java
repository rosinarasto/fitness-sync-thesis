package io.github.rosinarasto.sync.adapter.strava.model.dto;

import java.util.List;

/**
 * Record StravaActivityBatch.
 */
public record StravaActivityBatch(
        String athleteId,
        List<StravaActivityDto> activities,
        boolean isUpdate
) {
}
