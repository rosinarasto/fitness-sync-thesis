package io.github.rosinarasto.sync.demo;

import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaActivitiesCursorRepository;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import io.github.rosinarasto.sync.adapter.strava.model.StravaActivitiesCursorPhase;
import io.github.rosinarasto.sync.adapter.strava.service.SyncInitService;
import io.github.rosinarasto.sync.core.api.ActivitiesSyncTaskService;
import io.github.rosinarasto.sync.core.api.WeightSyncTaskService;
import io.github.rosinarasto.sync.core.jpa.entity.id.SyncTaskStatusId;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.jpa.repository.WeightSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class DemoSeedService {

    private final Clock clock;
    private final SyncInitService syncInitService;
    private final ActivitiesSyncTaskService activitiesSyncTaskService;
    private final WeightSyncTaskService weightSyncTaskService;
    private final StravaTokenRepository stravaTokenRepository;
    private final StravaActivitiesCursorRepository stravaActivitiesCursorRepository;
    private final ActivitiesSyncTaskStatusRepository activitiesStatusRepository;
    private final WeightSyncTaskStatusRepository weightStatusRepository;
    private final DemoAthleteRepository athleteRepository;
    private final DemoActivityRepository activityRepository;
    private final DemoWeightRepository weightRepository;
    private final DemoSyncEventRepository eventRepository;
    private final DemoQuotaService quotaService;
    private final DemoEventService eventService;

    public DemoSeedService(
            Clock clock,
            SyncInitService syncInitService,
            ActivitiesSyncTaskService activitiesSyncTaskService,
            WeightSyncTaskService weightSyncTaskService,
            StravaTokenRepository stravaTokenRepository,
            StravaActivitiesCursorRepository stravaActivitiesCursorRepository,
            ActivitiesSyncTaskStatusRepository activitiesStatusRepository,
            WeightSyncTaskStatusRepository weightStatusRepository,
            DemoAthleteRepository athleteRepository,
            DemoActivityRepository activityRepository,
            DemoWeightRepository weightRepository,
            DemoSyncEventRepository eventRepository,
            DemoQuotaService quotaService,
            DemoEventService eventService
    ) {
        this.clock = clock;
        this.syncInitService = syncInitService;
        this.activitiesSyncTaskService = activitiesSyncTaskService;
        this.weightSyncTaskService = weightSyncTaskService;
        this.stravaTokenRepository = stravaTokenRepository;
        this.stravaActivitiesCursorRepository = stravaActivitiesCursorRepository;
        this.activitiesStatusRepository = activitiesStatusRepository;
        this.weightStatusRepository = weightStatusRepository;
        this.athleteRepository = athleteRepository;
        this.activityRepository = activityRepository;
        this.weightRepository = weightRepository;
        this.eventRepository = eventRepository;
        this.quotaService = quotaService;
        this.eventService = eventService;
    }

    @Transactional
    public void reset() {
        stravaActivitiesCursorRepository.deleteAllInBatch();
        activityRepository.deleteAllInBatch();
        weightRepository.deleteAllInBatch();
        eventRepository.deleteAllInBatch();
        activitiesStatusRepository.deleteAllInBatch();
        weightStatusRepository.deleteAllInBatch();
        stravaTokenRepository.deleteAllInBatch();
        athleteRepository.deleteAllInBatch();

        athleteRepository.saveAll(List.of(
                new DemoAthleteEntity(101L, "Marek", 7, 78.4),
                new DemoAthleteEntity(102L, "Lucia", 4, 61.8),
                new DemoAthleteEntity(103L, "Tomas", 1, 84.2),
                new DemoAthleteEntity(104L, "Nina", 0, 56.9)
        ));

        Instant now = clock.instant();
        athleteRepository.findAll().forEach(athlete -> {
            Long athleteId = athlete.getAthleteId();
            stravaTokenRepository.save(new StravaTokenEntity(
                    athleteId,
                    "demo-access-" + athleteId,
                    "demo-refresh-" + athleteId,
                    now.plus(Duration.ofHours(6))
            ));
            syncInitService.initSyncTaskStatuses(athleteId);
        });

        activitiesSyncTaskService.setManualBoostForAthlete(102L, Duration.ofDays(15), false);
        activitiesSyncTaskService.setManualBoostForAthlete(104L, Duration.ofDays(15), false);
        weightSyncTaskService.setManualBoostForAthlete(102L);
        weightSyncTaskService.setManualBoostForAthlete(103L);

        List<Long> seededPendingIds = List.of(102001L, 102002L);
        stravaActivitiesCursorRepository.save(fetchDetailsCursor(102L, now.minus(Duration.ofMinutes(35)), seededPendingIds));
        activitiesStatusRepository.findById(new SyncTaskStatusId(102L, SyncTaskType.ACTIVITIES))
                .ifPresent(status -> {
                    status.setPriorityBoost(status.getPriorityBoost() + seededPendingIds.size());
                    activitiesStatusRepository.save(status);
                });

        quotaService.reset();
        eventService.record("Demo data reset", "Seeded athletes, sync_task_status rows, and an initial rate-limit snapshot.");
    }

    private StravaActivitiesCursorEntity fetchDetailsCursor(Long athleteId, Instant createdAt, List<Long> pendingIds) {
        StravaActivitiesCursorEntity cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(athleteId);
        cursor.setPhase(StravaActivitiesCursorPhase.FETCH_DETAILS);
        cursor.setNextPage(1);
        cursor.setPendingIds(new ArrayList<>(pendingIds));
        cursor.setPendingIndex(0);
        cursor.setLastPage(true);
        cursor.setCreatedAt(createdAt);
        cursor.setUpdatedAt(createdAt);
        return cursor;
    }
}
