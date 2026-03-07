package io.github.rosinarasto.sync.adapter.strava.service;

import java.util.List;

/**
 * Result of fetching a single page of activity IDs.
 */
public record ActivityIdPage(List<Long> ids, boolean lastPage) {
}
