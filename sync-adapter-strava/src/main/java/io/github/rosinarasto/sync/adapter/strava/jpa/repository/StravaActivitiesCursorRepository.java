package io.github.rosinarasto.sync.adapter.strava.jpa.repository;

import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;

/**
 * Repository for persisting incremental activities cursor state.
 */
@Repository
public interface StravaActivitiesCursorRepository extends JpaRepository<StravaActivitiesCursorEntity, Long> {

    void deleteAllByAthleteIdIn(Collection<Long> athleteId);
}
