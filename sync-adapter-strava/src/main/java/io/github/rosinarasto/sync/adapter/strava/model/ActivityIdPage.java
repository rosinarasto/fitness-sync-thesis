package io.github.rosinarasto.sync.adapter.strava.model;

import java.time.Instant;
import java.util.List;

/**
 * Result of fetching a single page of activity IDs.
 */
public record ActivityIdPage(List<Long> ids, Instant maxStartDate, boolean lastPage) {
}
