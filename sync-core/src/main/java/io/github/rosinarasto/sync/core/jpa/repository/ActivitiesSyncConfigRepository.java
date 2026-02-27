package io.github.rosinarasto.sync.core.jpa.repository;

import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncConfigEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repository for accessing activities sync config data.
 */
@Repository
public interface ActivitiesSyncConfigRepository extends JpaRepository<ActivitiesSyncConfigEntity, String> {
}
