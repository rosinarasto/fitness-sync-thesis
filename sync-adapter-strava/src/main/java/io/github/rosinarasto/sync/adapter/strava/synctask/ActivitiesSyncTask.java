package io.github.rosinarasto.sync.adapter.strava.synctask;

import io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink;
import io.github.rosinarasto.sync.adapter.strava.gateway.StravaGateway;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import io.github.rosinarasto.sync.adapter.strava.model.ActivityDto;
import io.github.rosinarasto.sync.adapter.strava.model.StravaActivityBatch;
import io.github.rosinarasto.sync.adapter.strava.service.TokenManagementService;
import io.github.rosinarasto.sync.core.api.CleanupAfterSuccess;
import io.github.rosinarasto.sync.core.api.SyncTask;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncConfigRepository;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;

/**
 * Synchronization task for activities sync.
 */
@Component
public class ActivitiesSyncTask implements CleanupAfterSuccess, SyncTask {

    private final static int DEFAULT_DAYS = 15;

    private final Logger logger = LoggerFactory.getLogger(ActivitiesSyncTask.class);

    private final TokenManagementService tokenManagementService;

    private final StravaGateway stravaGateway;

    private final StravaDataSink stravaDataSink;

    private final ActivitiesSyncConfigRepository activitiesSyncConfigRepository;
    private final StravaTokenRepository stravaTokenRepository;

    public ActivitiesSyncTask(
            TokenManagementService tokenManagementService,
            StravaGateway stravaGateway,
            StravaDataSink stravaDataSink,
            ActivitiesSyncConfigRepository activitiesSyncConfigRepository,
            StravaTokenRepository stravaTokenRepository
    ) {
        this.tokenManagementService = tokenManagementService;
        this.stravaGateway = stravaGateway;
        this.stravaDataSink = stravaDataSink;
        this.activitiesSyncConfigRepository = activitiesSyncConfigRepository;
        this.stravaTokenRepository = stravaTokenRepository;
    }

    @Override
    public SyncTaskType getTaskType() {
        return SyncTaskType.ACTIVITIES;
    }

    @Override
    public void cleanup(String subjectId) {
        var params = activitiesSyncConfigRepository.findById(subjectId).orElseThrow();
        params.setDays(DEFAULT_DAYS);
        params.setUpdate(false);
        activitiesSyncConfigRepository.save(params);
    }

    /**
     * Executes an activities sync for the given athlete:
     * <ol>
     *     <li>ensures the Strava token is valid</li>
     *     <li>loads per-athlete sync params (days/update)</li>
     *     <li>fetches activity IDs and then activity details from Strava</li>
     *     <li>persists the batch via {@link StravaDataSink}</li>
     *     <li>stores the last fetched timestamp</li>
     * </ol>
     *
     * @param subjectId athlete/subject id
     */
    @Override
    public void execute(String subjectId) {
        var token = stravaTokenRepository.findById(subjectId).orElseThrow();
        tokenManagementService.ensureValidToken(token);

        var params = activitiesSyncConfigRepository.findById(subjectId).orElseThrow();

        var activityIds = stravaGateway.getActivityIds(token, params.getDays());
        var activities = stravaGateway.fetchActivities(token, activityIds);

        long savedCount = stravaDataSink.persistActivities(
                new StravaActivityBatch(
                        subjectId,
                        activities,
                        params.isUpdate()
                )
        );

        params.setFetchedUntil(computeLatestInstant(activities));
        activitiesSyncConfigRepository.save(params);

        logger.info("Finished refreshing athlete {}, new activities: {}", subjectId, savedCount);
    }

    private Instant computeLatestInstant(List<ActivityDto> activities) {
        if (activities == null || activities.isEmpty()) {
            return null;
        }

        return activities.stream()
                .map(ActivityDto::startDateLocal)
                .filter(Objects::nonNull)
                .map(localDateTime -> localDateTime
                        .atZone(ZoneOffset.UTC)
                        .toInstant()
                )
                .max(Instant::compareTo)
                .orElse(null);
    }
}
