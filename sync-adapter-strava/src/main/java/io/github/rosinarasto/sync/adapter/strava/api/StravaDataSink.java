package io.github.rosinarasto.sync.adapter.strava.api;

import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaAthleteWeightDto;

import java.util.Collection;
import java.util.Set;

/**
 * Interface StravaDataSink.
 */
public interface StravaDataSink {

    /**
     * Returns Strava activity IDs that are already persisted for the given athlete.
     * <p>
     * This method is used by refresh runs to avoid fetching activity details for
     * activities that are already known locally. Implementations should perform a
     * batch lookup against the underlying store using the external Strava activity
     * identifier.
     * <p>
     * The returned IDs must be a subset of {@code stravaActivityIds}. Unknown IDs
     * should simply be omitted from the result.
     *
     * @param athleteId athlete id
     * @param stravaActivityIds candidate Strava activity IDs from the current page
     * @return subset of IDs that already exist in the local store
     */
    Set<Long> findExistingActivityIds(Long athleteId, Collection<Long> stravaActivityIds);

    /**
     * Persists a single activity for an athlete.
     * <p>
     * This method is intended for incremental synchronization.
     * Implementations are expected to provide an explicit transactional boundary
     * for the persistence operation so write is atomic.
     * <p>
     * If persistence fails, the implementation should throw an exception. The
     * current sync step is then considered failed and will be handled by the
     * sync engine retry/failure policy.
     * <p>
     * The {@link StravaActivityDto#stravaId()} value is the stable external
     * identifier of the Strava activity. Implementations should use it as a
     * unique business key (for example via a unique constraint or upsert logic)
     * to guarantee idempotent writes and avoid duplicates when the same
     * activity is synchronized more than once.
     *
     * @param athleteId athlete id
     * @param activity activity payload
     * @param isUpdate whether this write is part of an update run
     */
    void persistActivity(Long athleteId, StravaActivityDto activity, boolean isUpdate);

    /**
     * Persists a weight measurement for an athlete.
     * <p>
     * Implementations should also keep this operation atomic and throw an
     * exception on failure so the sync engine can mark the current step as
     * failed.
     *
     * @param weight athlete weight measurement
     */
    void persistWeight(StravaAthleteWeightDto weight);
}
