package io.github.rosinarasto.sync.adapter.strava.jpa.repository;

import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Optional;

/**
 * Repository for persisting incremental activities cursor state.
 */
@Repository
public interface StravaActivitiesCursorRepository extends JpaRepository<StravaActivitiesCursorEntity, Long> {

    /**
     * Same as {@link #findById(Object)} but ensures {@code pendingIds} is loaded.
     * <p>
     * This prevents LazyInitializationException when the sync task accesses the cursor
     * outside of a transactional boundary.
     */
    @EntityGraph(attributePaths = "pendingIds")
    Optional<StravaActivitiesCursorEntity> findWithPendingIdsByAthleteId(Long athleteId);

    void deleteAllByAthleteIdIn(Collection<Long> athleteId);
}
