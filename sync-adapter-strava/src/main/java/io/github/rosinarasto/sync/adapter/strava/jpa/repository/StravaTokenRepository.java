package io.github.rosinarasto.sync.adapter.strava.jpa.repository;

import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repository for accessing strava token data.
 */
@Repository
public interface StravaTokenRepository extends JpaRepository<StravaTokenEntity, String> {
}
