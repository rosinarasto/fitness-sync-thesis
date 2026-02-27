package io.github.rosinarasto.sync.adapter.strava.model;

import java.util.List;

/**
 * Record StravaActivityBatch.
 */
public record StravaActivityBatch(
        String athleteId,
        List<ActivityDto> activities,
        boolean isUpdate
) {
}
