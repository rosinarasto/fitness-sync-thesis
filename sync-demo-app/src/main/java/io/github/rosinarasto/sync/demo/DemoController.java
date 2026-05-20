package io.github.rosinarasto.sync.demo;

import io.github.rosinarasto.sync.adapter.strava.api.ActivitiesSyncRequestService;
import io.github.rosinarasto.sync.adapter.strava.api.WeightSyncRequestService;
import io.github.rosinarasto.sync.core.api.SyncEngine;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaActivitiesCursorRepository;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.SyncTaskStatusBaseEntity;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.jpa.repository.WeightSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.model.TaskState;
import io.github.rosinarasto.sync.core.service.SyncScoringService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@RestController
@RequestMapping("/api/demo")
public class DemoController {

    private final Clock clock;
    private final SyncEngine syncEngine;
    private final ActivitiesSyncRequestService activitiesSyncRequestService;
    private final WeightSyncRequestService weightSyncRequestService;
    private final SyncScoringService scoringService;
    private final DemoSeedService seedService;
    private final DemoEventService eventService;
    private final DemoQuotaService quotaService;
    private final ActivitiesSyncTaskStatusRepository activitiesStatusRepository;
    private final WeightSyncTaskStatusRepository weightStatusRepository;
    private final DemoAthleteRepository athleteRepository;
    private final StravaActivitiesCursorRepository cursorRepository;
    private final DemoActivityRepository activityRepository;
    private final DemoWeightRepository weightRepository;
    private final DemoSyncEventRepository eventRepository;

    public DemoController(
            Clock clock,
            SyncEngine syncEngine,
            ActivitiesSyncRequestService activitiesSyncRequestService,
            WeightSyncRequestService weightSyncRequestService,
            SyncScoringService scoringService,
            DemoSeedService seedService,
            DemoEventService eventService,
            DemoQuotaService quotaService,
            ActivitiesSyncTaskStatusRepository activitiesStatusRepository,
            WeightSyncTaskStatusRepository weightStatusRepository,
            DemoAthleteRepository athleteRepository,
            StravaActivitiesCursorRepository cursorRepository,
            DemoActivityRepository activityRepository,
            DemoWeightRepository weightRepository,
            DemoSyncEventRepository eventRepository
    ) {
        this.clock = clock;
        this.syncEngine = syncEngine;
        this.activitiesSyncRequestService = activitiesSyncRequestService;
        this.weightSyncRequestService = weightSyncRequestService;
        this.scoringService = scoringService;
        this.seedService = seedService;
        this.eventService = eventService;
        this.quotaService = quotaService;
        this.activitiesStatusRepository = activitiesStatusRepository;
        this.weightStatusRepository = weightStatusRepository;
        this.athleteRepository = athleteRepository;
        this.cursorRepository = cursorRepository;
        this.activityRepository = activityRepository;
        this.weightRepository = weightRepository;
        this.eventRepository = eventRepository;
    }

    @GetMapping
    public DemoSnapshot snapshot() {
        Map<Long, DemoAthleteEntity> athletesById = athleteRepository.findAll().stream()
                .collect(Collectors.toMap(DemoAthleteEntity::getAthleteId, Function.identity()));
        List<StravaActivitiesCursorEntity> cursors = cursorRepository.findAll().stream()
                .map(cursor -> cursorRepository.findWithPendingIdsByAthleteId(cursor.getAthleteId()).orElseThrow())
                .toList();
        Map<Long, StravaActivitiesCursorEntity> cursorsByAthlete = cursors.stream()
                .collect(Collectors.toMap(StravaActivitiesCursorEntity::getAthleteId, Function.identity()));

        List<StatusRow> statuses = Stream.concat(
                        activitiesStatusRepository.findAll().stream(),
                        weightStatusRepository.findAll().stream()
                )
                .map(status -> toStatusRow(status, athletesById, cursorsByAthlete))
                .sorted(statusRowComparator())
                .toList();

        return new DemoSnapshot(
                clock.instant(),
                quotaService.snapshot(),
                athletesById.values().stream()
                        .sorted(Comparator.comparing(DemoAthleteEntity::getAthleteId))
                        .map(this::toAthleteRow)
                        .toList(),
                statuses,
                cursors.stream()
                        .sorted(Comparator.comparing(StravaActivitiesCursorEntity::getAthleteId))
                        .map(cursor -> new CursorRow(
                                cursor.getAthleteId(),
                                cursor.getPhase().name(),
                                cursor.getNextPage(),
                                cursor.getPendingIndex(),
                                cursor.getPendingIds() == null ? 0 : cursor.getPendingIds().size(),
                                cursor.getPendingIds() == null ? 0 : Math.max(0, cursor.getPendingIds().size() - cursor.getPendingIndex()),
                                cursor.isLastPage(),
                                cursor.getCreatedAt()
                        ))
                        .toList(),
                activityRepository.findTop12ByOrderByStartedAtDesc().stream()
                        .map(activity -> new ActivityRow(activity.getAthleteId(), activity.getExternalId(), activity.getName(), activity.getDistanceKm(), activity.getStartedAt()))
                        .toList(),
                weightRepository.findTop12ByOrderByMeasuredAtDesc().stream()
                        .map(weight -> new WeightRow(weight.getAthleteId(), weight.getKilograms(), weight.getMeasuredAt()))
                        .toList(),
                eventRepository.findTop30ByOrderByOccurredAtDesc().stream()
                        .map(event -> new EventRow(event.getOccurredAt(), event.getTitle(), event.getBody()))
                        .toList()
        );
    }

    @PostMapping("/tick")
    public DemoSnapshot tick(@RequestParam(name = "interval", required = false) String interval) {
        if (interval == null || interval.isBlank()) {
            syncEngine.tick();
            eventService.record("SyncEngine.tick", "Executed with core default tickInterval=PT1M.");
            return snapshot();
        }

        Duration tickInterval = parseDuration(interval);
        syncEngine.tick(tickInterval);
        eventService.record("SyncEngine.tick", "Executed with tickInterval=" + tickInterval + ".");
        return snapshot();
    }

    @PostMapping("/reset")
    public DemoSnapshot reset() {
        seedService.reset();
        return snapshot();
    }

    @PostMapping("/fail-next/{athleteId}/{taskType}")
    public DemoSnapshot failNext(
            @PathVariable("athleteId") Long athleteId,
            @PathVariable("taskType") SyncTaskType taskType
    ) {
        DemoAthleteEntity athlete = athleteRepository.findById(athleteId)
                .orElseThrow(() -> new IllegalArgumentException("Demo athlete does not exist: " + athleteId));
        if (taskType == SyncTaskType.ACTIVITIES) {
            athlete.setFailNextActivities(true);
        } else {
            athlete.setFailNextWeight(true);
        }
        athleteRepository.save(athlete);
        eventService.record("Failure armed", athlete.getDisplayName() + " will fail next " + taskType + " execution.");
        return snapshot();
    }

    @PostMapping("/user/weight/{athleteId}")
    public DemoSnapshot requestWeightSync(@PathVariable("athleteId") Long athleteId) {
        weightSyncRequestService.refreshAthleteWeight(athleteId);
        eventService.record("User weight request", "Requested current weight synchronization for athlete " + athleteId + ".");
        return snapshot();
    }

    @PostMapping("/admin/activities/{athleteId}/manual")
    public DemoSnapshot requestAdminActivitiesSync(
            @PathVariable("athleteId") Long athleteId,
            @RequestParam(name = "days", defaultValue = "28") int days,
            @RequestParam(name = "update", defaultValue = "false") boolean update
    ) {
        activitiesSyncRequestService.refreshAthleteActivities(athleteId, lookBackWindow(days), update);
        eventService.record(
                "Admin manual activities sync",
                "Requested " + (update ? "update" : "refresh") + " activity synchronization for athlete " + athleteId + " over " + days + " days."
        );
        return snapshot();
    }

    @PostMapping("/admin/weight/{athleteId}")
    public DemoSnapshot forceAdminWeightSync(@PathVariable("athleteId") Long athleteId) {
        weightSyncRequestService.refreshAthleteWeight(athleteId);
        eventService.record("Admin weight sync", "Requested current weight re-synchronization for athlete " + athleteId + ".");
        return snapshot();
    }

    private StatusRow toStatusRow(
            SyncTaskStatusBaseEntity status,
            Map<Long, DemoAthleteEntity> athletesById,
            Map<Long, StravaActivitiesCursorEntity> cursorsByAthlete
    ) {
        DemoAthleteEntity athlete = athletesById.get(status.getAthleteId());
        StravaActivitiesCursorEntity cursor = cursorsByAthlete.get(status.getAthleteId());
        boolean blocked = status.getBlockedUntil() != null && status.getBlockedUntil().isAfter(clock.instant());
        String cursorPhase = "-";
        Integer pendingDetails = null;
        Long overrideDays = null;
        Boolean overrideIsUpdate = null;

        if (status.getTaskType() == SyncTaskType.ACTIVITIES) {
            ActivitiesSyncTaskStatusEntity activitiesStatus = (ActivitiesSyncTaskStatusEntity) status;
            cursorPhase = cursor == null ? "LIST_IDS" : cursor.getPhase().name();
            pendingDetails = cursor == null || cursor.getPendingIds() == null
                    ? 0
                    : Math.max(0, cursor.getPendingIds().size() - cursor.getPendingIndex());
            overrideDays = activitiesStatus.getOverrideLookBackWindow() == null
                    ? null
                    : activitiesStatus.getOverrideLookBackWindow().toDays();
            overrideIsUpdate = activitiesStatus.getOverrideIsUpdate();
        }

        return new StatusRow(
                status.getAthleteId(),
                athlete == null ? "unknown" : athlete.getDisplayName(),
                status.getTaskType(),
                status.getTaskState(),
                blocked,
                isInScoringPool(status, blocked),
                scoringService.score(status),
                status.getPriorityBoost(),
                status.getConsecutiveFailures(),
                status.getBlockedUntil(),
                status.getLastAttemptAt(),
                status.getLastSuccessAt(),
                cursorPhase,
                pendingDetails,
                overrideDays,
                overrideIsUpdate,
                truncate(status.getLastError())
        );
    }

    private boolean isInScoringPool(SyncTaskStatusBaseEntity status, boolean blocked) {
        if (blocked || status.getTaskState() != TaskState.ACTIVE) {
            return false;
        }

        return status.getTaskType() != SyncTaskType.WEIGHT || status.getPriorityBoost() > 0;
    }

    private Comparator<StatusRow> statusRowComparator() {
        return Comparator.comparing(StatusRow::inScoringPool).reversed()
                .thenComparing(Comparator.comparingInt(StatusRow::score).reversed())
                .thenComparing(status -> nullSafeInstant(status.lastAttemptAt()))
                .thenComparing(status -> nullSafeInstant(status.lastSuccessAt()))
                .thenComparing(StatusRow::athleteId);
    }

    private Instant nullSafeInstant(Instant instant) {
        return instant == null ? Instant.EPOCH : instant;
    }

    private AthleteRow toAthleteRow(DemoAthleteEntity athlete) {
        return new AthleteRow(
                athlete.getAthleteId(),
                athlete.getDisplayName(),
                athlete.getRemainingActivityBacklog(),
                activityRepository.countByAthleteId(athlete.getAthleteId()),
                athlete.getCurrentWeightKg(),
                athlete.isFailNextActivities(),
                athlete.isFailNextWeight()
        );
    }

    private Duration parseDuration(String value) {
        String normalized = value.trim().toUpperCase();
        if (normalized.endsWith("M") && !normalized.startsWith("PT")) {
            return Duration.ofMinutes(Long.parseLong(normalized.substring(0, normalized.length() - 1)));
        }
        if (normalized.endsWith("S") && !normalized.startsWith("PT")) {
            return Duration.ofSeconds(Long.parseLong(normalized.substring(0, normalized.length() - 1)));
        }
        return Duration.parse(normalized);
    }

    private Duration lookBackWindow(int days) {
        if (days < 1 || days > 365) {
            throw new IllegalArgumentException("Activity days must be between 1 and 365.");
        }
        return Duration.ofDays(days);
    }

    private String truncate(String value) {
        if (value == null || value.length() <= 220) {
            return value;
        }
        return value.substring(0, 220) + "...";
    }

    public record DemoSnapshot(
            Instant generatedAt,
            DemoQuotaService.QuotaSnapshot quota,
            List<AthleteRow> athletes,
            List<StatusRow> statuses,
            List<CursorRow> cursors,
            List<ActivityRow> activities,
            List<WeightRow> weights,
            List<EventRow> events
    ) {
    }

    public record AthleteRow(
            Long athleteId,
            String displayName,
            int remainingActivityBacklog,
            long persistedActivities,
            double currentWeightKg,
            boolean failNextActivities,
            boolean failNextWeight
    ) {
    }

    public record StatusRow(
            Long athleteId,
            String displayName,
            SyncTaskType taskType,
            TaskState taskState,
            boolean blocked,
            boolean inScoringPool,
            int score,
            int priorityBoost,
            int consecutiveFailures,
            Instant blockedUntil,
            Instant lastAttemptAt,
            Instant lastSuccessAt,
            String cursorPhase,
            Integer pendingDetails,
            Long overrideDays,
            Boolean overrideIsUpdate,
            String lastError
    ) {
    }

    public record CursorRow(
            Long athleteId,
            String phase,
            int nextPage,
            int pendingIndex,
            int pendingTotal,
            int pendingRemaining,
            boolean lastPage,
            Instant createdAt
    ) {
    }

    public record ActivityRow(Long athleteId, String externalId, String name, double distanceKm, Instant startedAt) {
    }

    public record WeightRow(Long athleteId, double kilograms, Instant measuredAt) {
    }

    public record EventRow(Instant occurredAt, String title, String body) {
    }
}
