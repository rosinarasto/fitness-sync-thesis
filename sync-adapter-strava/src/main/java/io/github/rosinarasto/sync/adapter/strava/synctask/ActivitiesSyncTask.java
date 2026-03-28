package io.github.rosinarasto.sync.adapter.strava.synctask;

import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesCursorService;
import io.github.rosinarasto.sync.adapter.strava.service.TokenManagementService;
import io.github.rosinarasto.sync.core.api.SyncTask;
import io.github.rosinarasto.sync.core.config.settings.ActivitiesSyncSettings;
import io.github.rosinarasto.sync.core.execution.statushandler.ActivitiesSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.model.SyncTaskType;

import java.time.Duration;

/**
 * Synchronization task for activities sync.
 */
public class ActivitiesSyncTask implements SyncTask {

    private final TokenManagementService tokenManagementService;
    private final ActivitiesSyncSettings settings;
    private final ActivitiesSyncTaskStatusHandler activitiesSyncTaskStatusHandler;
    private final StravaTokenRepository stravaTokenRepository;
    private final StravaActivitiesCursorService cursorService;
    private final ActivitiesSyncRunner runner;

    public ActivitiesSyncTask(
            TokenManagementService tokenManagementService,
            ActivitiesSyncSettings settings,
            ActivitiesSyncTaskStatusHandler activitiesSyncTaskStatusHandler,
            StravaTokenRepository stravaTokenRepository,
            StravaActivitiesCursorService cursorService,
            ActivitiesSyncRunner runner
    ) {
        this.tokenManagementService = tokenManagementService;
        this.settings = settings;
        this.activitiesSyncTaskStatusHandler = activitiesSyncTaskStatusHandler;
        this.stravaTokenRepository = stravaTokenRepository;
        this.cursorService = cursorService;
        this.runner = runner;
    }

    @Override
    public SyncTaskType getTaskType() {
        return SyncTaskType.ACTIVITIES;
    }

    @Override
    public void execute(Long athleteId) {
        var token = stravaTokenRepository.findById(athleteId)
                .orElseThrow(() -> new IllegalStateException("No Strava token found for athleteId=" + athleteId));
        tokenManagementService.ensureValidToken(token);

        var status = activitiesSyncTaskStatusHandler.getByAthleteIdOrThrow(athleteId);

        Duration lookBackWindow = status.getOverrideLookBackWindow() != null
                ? status.getOverrideLookBackWindow()
                : settings.defaultLookBackWindow();
        boolean isUpdate = status.getOverrideIsUpdate() != null ? status.getOverrideIsUpdate() : settings.defaultIsUpdate();

        int days = Math.toIntExact(lookBackWindow.toDays());
        StravaActivitiesCursorEntity cursor = cursorService.getOrCreate(athleteId, days, isUpdate);
        runner.runOneStep(athleteId, token, status, cursor, status.getFetchedUntil(), lookBackWindow, isUpdate);
    }
}
