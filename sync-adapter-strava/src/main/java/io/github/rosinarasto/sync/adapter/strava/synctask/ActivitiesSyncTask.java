package io.github.rosinarasto.sync.adapter.strava.synctask;

import io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityBatch;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesService;
import io.github.rosinarasto.sync.adapter.strava.service.TokenManagementService;
import io.github.rosinarasto.sync.core.api.SyncTask;
import io.github.rosinarasto.sync.core.config.settings.ActivitiesSyncSettings;
import io.github.rosinarasto.sync.core.execution.statushandler.ActivitiesSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Synchronization task for activities sync.
 */
@Component
public class ActivitiesSyncTask implements SyncTask {

    private final Logger logger = LoggerFactory.getLogger(ActivitiesSyncTask.class);

    private final StravaActivitiesService stravaActivitiesService;
    private final TokenManagementService tokenManagementService;

    private final StravaDataSink stravaDataSink;

    private final ActivitiesSyncSettings settings;
    private final ActivitiesSyncTaskStatusHandler activitiesSyncTaskStatusHandler;
    private final StravaTokenRepository stravaTokenRepository;

    public ActivitiesSyncTask(
            TokenManagementService tokenManagementService,
            StravaActivitiesService stravaActivitiesService,
            StravaDataSink stravaDataSink,
            ActivitiesSyncSettings settings,
            ActivitiesSyncTaskStatusHandler activitiesSyncTaskStatusHandler,
            StravaTokenRepository stravaTokenRepository
    ) {
        this.tokenManagementService = tokenManagementService;
        this.stravaActivitiesService = stravaActivitiesService;
        this.stravaDataSink = stravaDataSink;
        this.settings = settings;
        this.activitiesSyncTaskStatusHandler = activitiesSyncTaskStatusHandler;
        this.stravaTokenRepository = stravaTokenRepository;
    }

    @Override
    public SyncTaskType getTaskType() {
        return SyncTaskType.ACTIVITIES;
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
     * @param athleteId athlete id
     */
    @Override
    public void execute(Long athleteId) {
        var token = stravaTokenRepository.findById(athleteId).orElseThrow();
        tokenManagementService.ensureValidToken(token);

        var status = activitiesSyncTaskStatusHandler.getByAthleteIdOrThrow(athleteId);

        int days = status.getOverrideDays() != null ? status.getOverrideDays() : settings.defaultDays();
        boolean isUpdate = status.getOverrideIsUpdate() != null ? status.getOverrideIsUpdate() : settings.defaultIsUpdate();

        var activityIds = stravaActivitiesService.getActivityIds(token, days);
        var activities = stravaActivitiesService.fetchActivities(token, activityIds);

        long savedCount = stravaDataSink.persistActivities(
                new StravaActivityBatch(
                        athleteId,
                        activities,
                        isUpdate
                )
        );

        status.setFetchedUntil(computeLatestInstant(activities));
        activitiesSyncTaskStatusHandler.save(status);

        logger.info("Finished refreshing athlete {}, new activities: {}", athleteId, savedCount);
    }

    private Instant computeLatestInstant(List<StravaActivityDto> activities) {
        if (activities == null || activities.isEmpty()) {
            return null;
        }

        return activities.stream()
                .map(StravaActivityDto::startDate)
                .filter(Objects::nonNull)
                .max(Instant::compareTo)
                .orElse(null);
    }
}
