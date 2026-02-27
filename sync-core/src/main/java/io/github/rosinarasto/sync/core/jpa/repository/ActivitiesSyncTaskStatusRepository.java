package io.github.rosinarasto.sync.core.jpa.repository;

import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.id.SyncTaskStatusId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data repository for {@link ActivitiesSyncTaskStatusEntity}.
 * <p>
 * Provides queries used by the sync subsystem.
 */
@Repository
public interface ActivitiesSyncTaskStatusRepository extends JpaRepository<ActivitiesSyncTaskStatusEntity, SyncTaskStatusId> {

    /**
     * Finds all activity sync task statuses that are not blocked at the current time.
     *
     * @return list of non-blocked statuses
     */
    @Query("""
                select asts
                from ActivitiesSyncTaskStatusEntity asts
                where asts.taskState = "ACTIVE"
                    and (asts.blockedUntil is null
                        or asts.blockedUntil < CURRENT_TIMESTAMP)
            """)
    List<ActivitiesSyncTaskStatusEntity> findAllNonBlocked();

    /**
     * Finds activity sync task status for a specific subject.
     *
     * @param subjectId subject identifier
     * @return status for the subject, if present
     */
    @Query("""
                select asts
                from ActivitiesSyncTaskStatusEntity asts
                where asts.taskState = "ACTIVE"
                    and asts.subjectId = :subjectId
                    and (asts.blockedUntil is null
                        or asts.blockedUntil < CURRENT_TIMESTAMP)
            """)
    Optional<ActivitiesSyncTaskStatusEntity> findBySubjectId(@Param("subjectId") String subjectId);
}
