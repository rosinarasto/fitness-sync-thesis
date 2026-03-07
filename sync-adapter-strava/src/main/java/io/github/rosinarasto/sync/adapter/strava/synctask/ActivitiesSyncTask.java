package io.github.rosinarasto.sync.adapter.strava.synctask;

import io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorPhase;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto;
import io.github.rosinarasto.sync.adapter.strava.service.ActivityIdPage;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesCursorService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesService;
import io.github.rosinarasto.sync.adapter.strava.service.TokenManagementService;
import io.github.rosinarasto.sync.core.api.SyncTask;
import io.github.rosinarasto.sync.core.config.settings.ActivitiesSyncSettings;
import io.github.rosinarasto.sync.core.execution.statushandler.ActivitiesSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.List;

/**
 * Synchronization task for activities sync.
 */
public class ActivitiesSyncTask implements SyncTask {

    private final Logger logger = LoggerFactory.getLogger(ActivitiesSyncTask.class);

    private final StravaActivitiesService stravaActivitiesService;
    private final TokenManagementService tokenManagementService;

    private final StravaDataSink stravaDataSink;

    private final ActivitiesSyncSettings settings;
    private final ActivitiesSyncTaskStatusHandler activitiesSyncTaskStatusHandler;
    private final StravaTokenRepository stravaTokenRepository;
    private final StravaActivitiesCursorService cursorService;

    public ActivitiesSyncTask(
            TokenManagementService tokenManagementService,
            StravaActivitiesService stravaActivitiesService,
            StravaDataSink stravaDataSink,
            ActivitiesSyncSettings settings,
            ActivitiesSyncTaskStatusHandler activitiesSyncTaskStatusHandler,
            StravaTokenRepository stravaTokenRepository,
            StravaActivitiesCursorService cursorService
    ) {
        this.tokenManagementService = tokenManagementService;
        this.stravaActivitiesService = stravaActivitiesService;
        this.stravaDataSink = stravaDataSink;
        this.settings = settings;
        this.activitiesSyncTaskStatusHandler = activitiesSyncTaskStatusHandler;
        this.stravaTokenRepository = stravaTokenRepository;
        this.cursorService = cursorService;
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

        StravaActivitiesCursorEntity cursor = cursorService.getOrCreate(athleteId, days, isUpdate);

        if (cursor.getPhase() == StravaActivitiesCursorPhase.LIST_IDS) {
            fetchOneIdsPage(cursor, token, status.getFetchedUntil(), days, isUpdate);
            return;
        }

        fetchOneActivityDetail(cursor, athleteId, token, isUpdate);

        if (cursorCompleted(cursor)) {
            status.setFetchedUntil(cursor.getMaxStartDate());
            activitiesSyncTaskStatusHandler.save(status);
            cursorService.delete(athleteId);
            return;
        }

        cursorService.save(cursor);
    }

    private void fetchOneIdsPage(
            StravaActivitiesCursorEntity cursor,
            io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity token,
            Instant fetchedUntil,
            int days,
            boolean isUpdate
    ) {
        ActivityIdPage pageResult = stravaActivitiesService.getActivityIds(
                token,
                cursor.getNextPage(),
                days,
                fetchedUntil,
                isUpdate
        );

        cursor.setPendingIds(pageResult.ids());
        cursor.setPendingIndex(0);
        cursor.setLastPage(pageResult.lastPage());
        cursor.setPhase(StravaActivitiesCursorPhase.FETCH_DETAILS);
        cursorService.save(cursor);
    }

    private void fetchOneActivityDetail(
            StravaActivitiesCursorEntity cursor,
            Long athleteId,
            io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity token,
            boolean isUpdate
    ) {
        List<Long> pending = cursor.getPendingIds();
        int idx = cursor.getPendingIndex();

        if (pending == null || pending.isEmpty() || idx >= pending.size()) {
            if (!cursor.isLastPage()) {
                cursor.setNextPage(cursor.getNextPage() + 1);
                cursor.setPhase(StravaActivitiesCursorPhase.LIST_IDS);
            }
            return;
        }

        long activityId = pending.get(idx);
        StravaActivityDto activity = stravaActivitiesService.fetchActivity(token, activityId);

        stravaDataSink.persistActivity(athleteId, activity, isUpdate);

        Instant startDate = activity != null ? activity.startDate() : null;
        if (startDate != null && (cursor.getMaxStartDate() == null || startDate.isAfter(cursor.getMaxStartDate()))) {
            cursor.setMaxStartDate(startDate);
        }

        cursor.setPendingIndex(idx + 1);
    }

    private boolean cursorCompleted(StravaActivitiesCursorEntity cursor) {
        if (cursor.getPhase() == StravaActivitiesCursorPhase.LIST_IDS) {
            return false;
        }

        List<Long> pending = cursor.getPendingIds();
        if (pending == null) {
            return cursor.isLastPage();
        }

        return cursor.isLastPage() && cursor.getPendingIndex() >= pending.size();
    }

}
