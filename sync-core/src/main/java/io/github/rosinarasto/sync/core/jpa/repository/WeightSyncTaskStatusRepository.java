package io.github.rosinarasto.sync.core.jpa.repository;

import io.github.rosinarasto.sync.core.jpa.entity.WeightSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.id.SyncTaskStatusId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data repository for {@link WeightSyncTaskStatusEntity}.
 * <p>
 * Provides queries used by the sync subsystem.
 */
@Repository
public interface WeightSyncTaskStatusRepository extends JpaRepository<WeightSyncTaskStatusEntity, SyncTaskStatusId> {

    /**
     * Finds all weight sync task statuses that are not blocked at the current time and have manual boost enabled.
     *
     * @return list of non-blocked statuses with manual boost
     */
    @Query("""
                select wsts
                from WeightSyncTaskStatusEntity wsts
                where wsts.taskState = io.github.rosinarasto.sync.core.model.TaskState.ACTIVE
                    and wsts.manualBoost > 0
                    and (wsts.blockedUntil is null
                        or wsts.blockedUntil < CURRENT_TIMESTAMP)
            """)
    List<WeightSyncTaskStatusEntity> findAllNonBlocked();

    /**
     * Finds all weight sync task statuses that are not blocked at the current time and have manual boost enabled.
     * <p>
     * NOTE: This method exists because weight sync is currently scheduled only when manually boosted.
     */
    @Query("""
                select wsts
                from WeightSyncTaskStatusEntity wsts
                where wsts.taskState = io.github.rosinarasto.sync.core.model.TaskState.ACTIVE
                    and wsts.manualBoost > 0
                    and (wsts.blockedUntil is null
                        or wsts.blockedUntil < CURRENT_TIMESTAMP)
            """)
    List<WeightSyncTaskStatusEntity> findAllNonBlockedBoosted();

    /**
     * Finds weight sync task status for a specific athlete.
     *
     * @param athleteId athlete identifier
     * @return status for the athlete, if present
     */
    @Query("""
                select wsts
                from WeightSyncTaskStatusEntity wsts
                where wsts.taskState = io.github.rosinarasto.sync.core.model.TaskState.ACTIVE
                    and wsts.athleteId = :athleteId
                    and (wsts.blockedUntil is null
                        or wsts.blockedUntil < CURRENT_TIMESTAMP)
            """)
    Optional<WeightSyncTaskStatusEntity> findByAthleteId(@Param("athleteId") Long athleteId);
}
