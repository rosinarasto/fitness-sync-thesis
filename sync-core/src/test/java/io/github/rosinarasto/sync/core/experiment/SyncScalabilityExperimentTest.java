package io.github.rosinarasto.sync.core.experiment;

import io.github.rosinarasto.sync.core.api.RateLimitService;
import io.github.rosinarasto.sync.core.api.SyncTask;
import io.github.rosinarasto.sync.core.config.settings.SyncScoringSettings;
import io.github.rosinarasto.sync.core.config.settings.FixedSyncScoringSettingsResolver;
import io.github.rosinarasto.sync.core.execution.SyncExecutor;
import io.github.rosinarasto.sync.core.execution.statushandler.ActivitiesSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.execution.statushandler.WeightSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.WeightSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.id.SyncTaskStatusId;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.jpa.repository.WeightSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.model.ExecutableSyncCandidate;
import io.github.rosinarasto.sync.core.model.RateLimitSnapshot;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.model.TaskState;
import io.github.rosinarasto.sync.core.orchestration.SyncOrchestrator;
import io.github.rosinarasto.sync.core.orchestration.registry.SyncTaskRegistry;
import io.github.rosinarasto.sync.core.orchestration.registry.SyncTaskStatusHandlerRegistry;
import io.github.rosinarasto.sync.core.policy.BackoffPolicy;
import io.github.rosinarasto.sync.core.policy.RetryPolicy;
import io.github.rosinarasto.sync.core.service.SyncScoringService;
import io.github.rosinarasto.sync.core.service.SyncTaskStatusService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;

import java.util.function.Function;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SyncScalabilityExperimentTest {

    private static final Instant START_AT = Instant.parse("2026-01-01T00:00:00Z");
    private static final Duration TICK_INTERVAL = Duration.ofMinutes(1);
    private static final Duration NAIVE_TICK_INTERVAL = Duration.ofHours(1);
    private static final int REQUESTS_PER_ATHLETE = 3;
    private static final int RATE_LIMIT_PER_TICK = 20;
    private static final int NAIVE_BATCH_DIVISOR = 4;
    private static final int MAX_TICKS = 500;

    @Test
    void rateLimitAwareScheduling_canBeComparedAgainstHourlyQuarterBatchNaiveBaseline() {
        List<Integer> athleteCounts = List.of(10, 50, 100, 250, 500, 1000, 2000, 5000, 10000);

        List<ExperimentResult> results = athleteCounts.stream()
                .map(this::runScenario)
                .toList();

        System.out.println("athletes,core_requests,core_429,core_exhausted_ticks,core_covered,core_completed,core_coverage_pct,core_avg_first_sync_delay_min,naive_requests,naive_429,naive_exhausted_ticks,naive_covered,naive_completed,naive_coverage_pct,naive_avg_first_sync_delay_min");
        for (ExperimentResult result : results) {
            System.out.printf(
                    "%d,%d,%d,%d,%d,%d,%.2f,%.2f,%d,%d,%d,%d,%d,%.2f,%.2f%n",
                    result.athleteCount(),
                    result.coreRequestCount(),
                    result.core429Count(),
                    result.coreExhaustedTicks(),
                    result.coreCoveredAthletes(),
                    result.coreCompletedAthletes(),
                    result.coreCoveragePercent(),
                    result.coreAverageFirstSyncDelayMinutes(),
                    result.naiveRequestCount(),
                    result.naive429Count(),
                    result.naiveExhaustedTicks(),
                    result.naiveCoveredAthletes(),
                    result.naiveCompletedAthletes(),
                    result.naiveCoveragePercent(),
                    result.naiveAverageFirstSyncDelayMinutes()
            );

            assertTrue(result.core429Count() <= result.naive429Count());
            assertTrue(result.coreExhaustedTicks() <= result.naiveExhaustedTicks());
            assertTrue(result.coreCoveragePercent() >= result.naiveCoveragePercent());
            assertTrue(result.coreRequestCount() <= result.naiveRequestCount());

            int naiveCompletionCapacity = MAX_TICKS * RATE_LIMIT_PER_TICK / REQUESTS_PER_ATHLETE;
            if (result.athleteCount() <= naiveCompletionCapacity) {
                assertEquals(result.athleteCount(), result.naiveCompletedAthletes());
            }
        }

        ExperimentResult small = results.get(0);
        assertEquals(small.athleteCount(), small.coreCompletedAthletes());
        assertEquals(small.athleteCount(), small.naiveCompletedAthletes());

        ExperimentResult large = results.get(results.size() - 1);
        assertTrue(large.naive429Count() > 0);
        assertEquals(0, large.core429Count());
        assertTrue(large.coreCoveragePercent() > large.naiveCoveragePercent());
    }

    @Test
    void scoringProfiles_canBeComparedByFairness_underHighLoad() {
        int athleteCount = 10_000;

        List<ScoringProfile> profiles = List.of(
                new ScoringProfile("defaults", SyncScoringSettings.defaults()),
                new ScoringProfile("adaptive_linear", adaptiveLinearScoringSettings(athleteCount)),
                new ScoringProfile("balanced", balancedScoringSettings()),
                new ScoringProfile("coverage_first", coverageFirstScoringSettings()),
                new ScoringProfile("completion_first", completionFirstScoringSettings())
        );

        List<ProfileResult> results = profiles.stream()
                .map(profile -> new ProfileResult(profile.name(), runCoreStrategy(athleteCount, profile.settings())))
                .sorted(Comparator.comparingDouble((ProfileResult result) -> result.outcome().progressFairnessIndex()).reversed())
                .toList();

        System.out.println("profile,requests,covered,completed,coverage_pct,avg_first_sync_delay_min,progress_fairness");
        for (ProfileResult result : results) {
            SimulationOutcome outcome = result.outcome();
            System.out.printf(
                    "%s,%d,%d,%d,%.2f,%.2f,%.6f%n",
                    result.profileName(),
                    outcome.totalRequests(),
                    outcome.coveredAthletes(),
                    outcome.completedAthletes(),
                    outcome.coveragePercent(),
                    outcome.averageFirstSyncDelayMinutes(),
                    outcome.progressFairnessIndex()
            );
        }

        ProfileResult defaults = findProfile(results, "defaults");
        ProfileResult adaptiveLinear = findProfile(results, "adaptive_linear");
        ProfileResult coverageFirst = findProfile(results, "coverage_first");
        ProfileResult completionFirst = findProfile(results, "completion_first");

        assertTrue(adaptiveLinear.outcome().progressFairnessIndex() > defaults.outcome().progressFairnessIndex());
        assertTrue(adaptiveLinear.outcome().averageFirstSyncDelayMinutes() < defaults.outcome().averageFirstSyncDelayMinutes());
        assertTrue(coverageFirst.outcome().progressFairnessIndex() > defaults.outcome().progressFairnessIndex());
        assertTrue(coverageFirst.outcome().averageFirstSyncDelayMinutes() < defaults.outcome().averageFirstSyncDelayMinutes());
        assertTrue(coverageFirst.outcome().coveragePercent() >= defaults.outcome().coveragePercent());
        assertTrue(completionFirst.outcome().progressFairnessIndex() < coverageFirst.outcome().progressFairnessIndex());
    }

    private ExperimentResult runScenario(int athleteCount) {
        SimulationOutcome core = runCoreStrategy(athleteCount);
        SimulationOutcome naive = runNaiveStrategy(athleteCount);

        return new ExperimentResult(
                athleteCount,
                core.totalRequests(),
                core.rateLimitExceededCount(),
                core.exhaustedTicks(),
                core.coveredAthletes(),
                core.completedAthletes(),
                core.coveragePercent(),
                core.averageFirstSyncDelayMinutes(),
                naive.totalRequests(),
                naive.rateLimitExceededCount(),
                naive.exhaustedTicks(),
                naive.coveredAthletes(),
                naive.completedAthletes(),
                naive.coveragePercent(),
                naive.averageFirstSyncDelayMinutes()
        );
    }

    private SimulationOutcome runCoreStrategy(int athleteCount) {
        return runCoreStrategy(athleteCount, coverageFirstScoringSettings());
    }

    private SimulationOutcome runCoreStrategy(int athleteCount, SyncScoringSettings scoringSettings) {
        MutableClock clock = new MutableClock(START_AT, ZoneOffset.UTC);
        InMemoryActivitiesRepository activitiesRepository = new InMemoryActivitiesRepository(createStatuses(athleteCount), clock);
        EmptyWeightRepository weightRepository = new EmptyWeightRepository();

        ActivitiesSyncTaskStatusHandler activitiesHandler = new ActivitiesSyncTaskStatusHandler(activitiesRepository);
        WeightSyncTaskStatusHandler weightHandler = new WeightSyncTaskStatusHandler(weightRepository);

        SimulatedApiBudget budget = new SimulatedApiBudget(RATE_LIMIT_PER_TICK);
        SimulationTask simulationTask = new SimulationTask(activitiesRepository, budget, REQUESTS_PER_ATHLETE, clock);

        SyncScoringService scoringService = new SyncScoringService(clock);
        SyncTaskStatusService statusService = new SyncTaskStatusService(activitiesRepository, weightRepository);
        RateLimitService rateLimitService = new FixedPerTickRateLimitService(RATE_LIMIT_PER_TICK);
        SyncTaskRegistry taskRegistry = new SyncTaskRegistry(List.of(simulationTask));
        SyncTaskStatusHandlerRegistry handlerRegistry = new SyncTaskStatusHandlerRegistry(List.of(activitiesHandler, weightHandler));
        SyncOrchestrator orchestrator = new SyncOrchestrator(
                scoringService,
                new FixedSyncScoringSettingsResolver(scoringSettings),
                statusService,
                rateLimitService,
                taskRegistry,
                handlerRegistry
        );
        SyncExecutor executor = new SyncExecutor(clock, new BackoffPolicy(), new RetryPolicy());

        int ticks = 0;
        while (!activitiesRepository.allCompleted() && ticks < MAX_TICKS) {
            budget.resetTick();
            simulationTask.resetTick();

            List<ExecutableSyncCandidate> candidates = orchestrator.computeCandidates(TICK_INTERVAL);
            for (ExecutableSyncCandidate candidate : candidates) {
                executor.execute(candidate);
            }

            simulationTask.finishTick();
            ticks++;
            clock.advance(TICK_INTERVAL);
        }

        return new SimulationOutcome(
                simulationTask.totalRequests(),
                simulationTask.rateLimitExceededCount(),
                simulationTask.exhaustedTicks(),
                activitiesRepository.coveredAthletes(),
                activitiesRepository.completedAthletes(),
                activitiesRepository.coveragePercent(),
                activitiesRepository.averageFirstSyncDelayMinutes(START_AT, clock.instant()),
                activitiesRepository.progressFairnessIndex()
        );
    }

    private SimulationOutcome runNaiveStrategy(int athleteCount) {
        MutableClock clock = new MutableClock(START_AT, ZoneOffset.UTC);
        InMemoryActivitiesRepository activitiesRepository = new InMemoryActivitiesRepository(createStatuses(athleteCount), clock);
        SimulatedApiBudget budget = new SimulatedApiBudget(RATE_LIMIT_PER_TICK);

        int totalRequests = 0;
        int rateLimitExceededCount = 0;
        int exhaustedTicks = 0;
        int ticks = 0;
        int batchSize = Math.max(1, (athleteCount + NAIVE_BATCH_DIVISOR - 1) / NAIVE_BATCH_DIVISOR);
        List<Long> pendingManualRequests = createAthleteIds(athleteCount);

        while (!activitiesRepository.allCompleted() && ticks < MAX_TICKS) {
            budget.resetTick();
            boolean exhaustedThisTick = false;

            if (!pendingManualRequests.isEmpty()) {
                for (Long athleteId : pendingManualRequests) {
                    Optional<ActivitiesSyncTaskStatusEntity> manualStatus = activitiesRepository.findByAthleteId(athleteId);
                    if (manualStatus.isEmpty()) {
                        continue;
                    }

                    NaiveSyncAttemptOutcome outcome = executeNaiveImmediateSync(
                            manualStatus.get(),
                            activitiesRepository,
                            budget,
                            clock
                    );
                    totalRequests += outcome.successfulRequests();
                    rateLimitExceededCount += outcome.rateLimitExceededCount();
                    exhaustedThisTick = exhaustedThisTick || outcome.exhausted();
                }
                pendingManualRequests = List.of();
            }

            List<ActivitiesSyncTaskStatusEntity> batch = activitiesRepository.findAllNonBlocked().stream()
                    .sorted(Comparator.comparing(
                            ActivitiesSyncTaskStatusEntity::getLastSuccessAt,
                            Comparator.nullsFirst(Comparator.naturalOrder())
                    ))
                    .limit(batchSize)
                    .toList();

            for (ActivitiesSyncTaskStatusEntity status : batch) {
                NaiveSyncAttemptOutcome outcome = executeNaiveImmediateSync(
                        status,
                        activitiesRepository,
                        budget,
                        clock
                );
                totalRequests += outcome.successfulRequests();
                rateLimitExceededCount += outcome.rateLimitExceededCount();
                exhaustedThisTick = exhaustedThisTick || outcome.exhausted();
            }

            if (exhaustedThisTick) {
                exhaustedTicks++;
            }

            ticks++;
            clock.advance(NAIVE_TICK_INTERVAL);
        }

        return new SimulationOutcome(
                totalRequests,
                rateLimitExceededCount,
                exhaustedTicks,
                activitiesRepository.coveredAthletes(),
                activitiesRepository.completedAthletes(),
                activitiesRepository.coveragePercent(),
                activitiesRepository.averageFirstSyncDelayMinutes(START_AT, clock.instant()),
                activitiesRepository.progressFairnessIndex()
        );
    }

    private NaiveSyncAttemptOutcome executeNaiveImmediateSync(
            ActivitiesSyncTaskStatusEntity status,
            InMemoryActivitiesRepository repository,
            SimulatedApiBudget budget,
            Clock clock
    ) {
        int successfulRequests = 0;
        int rateLimitExceededCount = 0;

        status.setLastAttemptAt(clock.instant());

        while (repository.progressOf(status.getAthleteId()) < REQUESTS_PER_ATHLETE) {
            if (!budget.tryConsume()) {
                rateLimitExceededCount++;
                return new NaiveSyncAttemptOutcome(successfulRequests, rateLimitExceededCount, true);
            }

            successfulRequests++;
            int progress = repository.incrementProgress(status.getAthleteId());
            if (progress >= REQUESTS_PER_ATHLETE) {
                status.setLastSuccessAt(clock.instant());
            }
        }

        return new NaiveSyncAttemptOutcome(successfulRequests, rateLimitExceededCount, false);
    }

    private List<ActivitiesSyncTaskStatusEntity> createStatuses(int athleteCount) {
        List<ActivitiesSyncTaskStatusEntity> statuses = new ArrayList<>();
        for (long athleteId = 1; athleteId <= athleteCount; athleteId++) {
            statuses.add(new ActivitiesSyncTaskStatusEntity(athleteId));
        }
        return statuses;
    }

    private List<Long> createAthleteIds(int athleteCount) {
        List<Long> athleteIds = new ArrayList<>();
        for (long athleteId = 1; athleteId <= athleteCount; athleteId++) {
            athleteIds.add(athleteId);
        }
        return athleteIds;
    }

    private SyncScoringSettings balancedScoringSettings() {
        return new SyncScoringSettings(
                100,
                5,
                10,
                Duration.ofHours(4),
                Duration.ofHours(24),
                2,
                Duration.ofHours(6),
                25
        );
    }

    private SyncScoringSettings adaptiveLinearScoringSettings(int athleteCount) {
        return SyncScoringSettings.recommendedSyncScoringSettings(
                athleteCount,
                TICK_INTERVAL,
                RATE_LIMIT_PER_TICK
        );
    }

    private SyncScoringSettings coverageFirstScoringSettings() {
        return new SyncScoringSettings(
                100,
                5,
                10,
                Duration.ofHours(1),
                Duration.ofHours(1),
                0,
                Duration.ofDays(1),
                100
        );
    }

    private SyncScoringSettings completionFirstScoringSettings() {
        return new SyncScoringSettings(
                100,
                5,
                10,
                Duration.ofHours(8),
                Duration.ofHours(72),
                2,
                Duration.ZERO,
                0
        );
    }

    private record ExperimentResult(
            int athleteCount,
            int coreRequestCount,
            int core429Count,
            int coreExhaustedTicks,
            int coreCoveredAthletes,
            int coreCompletedAthletes,
            double coreCoveragePercent,
            double coreAverageFirstSyncDelayMinutes,
            int naiveRequestCount,
            int naive429Count,
            int naiveExhaustedTicks,
            int naiveCoveredAthletes,
            int naiveCompletedAthletes,
            double naiveCoveragePercent,
            double naiveAverageFirstSyncDelayMinutes
    ) {}

    private record SimulationOutcome(
            int totalRequests,
            int rateLimitExceededCount,
            int exhaustedTicks,
            int coveredAthletes,
            int completedAthletes,
            double coveragePercent,
            double averageFirstSyncDelayMinutes,
            double progressFairnessIndex
    ) {}

    private record NaiveSyncAttemptOutcome(int successfulRequests, int rateLimitExceededCount, boolean exhausted) {}

    private record ScoringProfile(String name, SyncScoringSettings settings) {}

    private record ProfileResult(String profileName, SimulationOutcome outcome) {}

    private ProfileResult findProfile(List<ProfileResult> results, String profileName) {
        return results.stream()
                .filter(result -> result.profileName().equals(profileName))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Missing profile result: " + profileName));
    }

    private static final class MutableClock extends Clock {

        private Instant now;
        private final ZoneId zoneId;

        private MutableClock(Instant now, ZoneId zoneId) {
            this.now = now;
            this.zoneId = zoneId;
        }

        @Override
        public ZoneId getZone() {
            return zoneId;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new MutableClock(now, zone);
        }

        @Override
        public Instant instant() {
            return now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }
    }

    private static final class FixedPerTickRateLimitService implements RateLimitService {

        private final int allowed;

        private FixedPerTickRateLimitService(int allowed) {
            this.allowed = allowed;
        }

        @Override
        public void update(RateLimitSnapshot rateLimitSnapshot) {
        }

        @Override
        public int allowedFor(Duration horizon) {
            return allowed;
        }
    }

    private static final class SimulatedApiBudget {

        private final int limitPerTick;
        private int consumed;

        private SimulatedApiBudget(int limitPerTick) {
            this.limitPerTick = limitPerTick;
        }

        boolean tryConsume() {
            if (consumed >= limitPerTick) {
                return false;
            }
            consumed++;
            return true;
        }

        void resetTick() {
            consumed = 0;
        }
    }

    private static final class SimulationTask implements SyncTask {

        private final InMemoryActivitiesRepository repository;
        private final SimulatedApiBudget budget;
        private final int requestsPerAthlete;
        private final Clock clock;
        private int totalRequests;
        private int rateLimitExceededCount;
        private int exhaustedTicks;
        private boolean exhaustedThisTick;

        private SimulationTask(InMemoryActivitiesRepository repository, SimulatedApiBudget budget, int requestsPerAthlete, Clock clock) {
            this.repository = repository;
            this.budget = budget;
            this.requestsPerAthlete = requestsPerAthlete;
            this.clock = clock;
        }

        void resetTick() {
            exhaustedThisTick = false;
        }

        void finishTick() {
            if (exhaustedThisTick) {
                exhaustedTicks++;
            }
        }

        @Override
        public SyncTaskType getTaskType() {
            return SyncTaskType.ACTIVITIES;
        }

        @Override
        public void execute(Long athleteId) {
            if (!budget.tryConsume()) {
                rateLimitExceededCount++;
                exhaustedThisTick = true;
                throw new io.github.rosinarasto.sync.core.exception.RateLimitExceededException("mocked 429");
            }

            totalRequests++;
            int progress = repository.incrementProgress(athleteId);
            if (progress >= requestsPerAthlete) {
                repository.findStatusByAthleteId(athleteId).ifPresent(status -> status.setLastSuccessAt(clock.instant()));
            }
        }

        int totalRequests() {
            return totalRequests;
        }

        int rateLimitExceededCount() {
            return rateLimitExceededCount;
        }

        int exhaustedTicks() {
            return exhaustedTicks;
        }
    }

    private static final class InMemoryActivitiesRepository implements ActivitiesSyncTaskStatusRepository {

        private final Map<Long, ActivitiesSyncTaskStatusEntity> statuses = new LinkedHashMap<>();
        private final Map<Long, Integer> progress = new LinkedHashMap<>();
        private final Map<Long, Instant> firstSuccessAt = new LinkedHashMap<>();
        private final Clock clock;

        private InMemoryActivitiesRepository(List<ActivitiesSyncTaskStatusEntity> initialStatuses, Clock clock) {
            this.clock = clock;
            for (ActivitiesSyncTaskStatusEntity status : initialStatuses) {
                statuses.put(status.getAthleteId(), status);
                progress.put(status.getAthleteId(), 0);
            }
        }

        int incrementProgress(Long athleteId) {
            int current = progress.getOrDefault(athleteId, 0);
            int next = current + 1;
            progress.put(athleteId, next);
            if (current == 0) {
                firstSuccessAt.put(athleteId, clock.instant());
            }
            return next;
        }

        int progressOf(Long athleteId) {
            return progress.getOrDefault(athleteId, 0);
        }

        int coveredAthletes() {
            return (int) progress.values().stream().filter(value -> value > 0).count();
        }

        int completedAthletes() {
            return (int) progress.values().stream().filter(value -> value >= REQUESTS_PER_ATHLETE).count();
        }

        double coveragePercent() {
            if (statuses.isEmpty()) {
                return 0.0;
            }

            return coveredAthletes() * 100.0 / statuses.size();
        }

        double averageFirstSyncDelayMinutes(Instant startAt, Instant finishedAt) {
            if (statuses.isEmpty()) {
                return 0.0;
            }

            long cappedDelayMinutes = Duration.between(startAt, finishedAt).toMinutes();

            return statuses.keySet().stream()
                    .mapToLong(athleteId -> {
                        Instant firstSuccess = firstSuccessAt.get(athleteId);
                        if (firstSuccess == null) {
                            return cappedDelayMinutes;
                        }
                        return Duration.between(startAt, firstSuccess).toMinutes();
                    })
                    .average()
                    .orElse(0.0);
        }

        double progressFairnessIndex() {
            if (statuses.isEmpty()) {
                return 0.0;
            }

            double sum = progress.values().stream()
                    .mapToDouble(Integer::doubleValue)
                    .sum();

            double sumSquares = progress.values().stream()
                    .mapToDouble(value -> value * (double) value)
                    .sum();

            if (sum == 0.0 || sumSquares == 0.0) {
                return 0.0;
            }

            int athleteCount = statuses.size();
            return (sum * sum) / (athleteCount * sumSquares);
        }

        boolean allCompleted() {
            return completedAthletes() == statuses.size();
        }

        @Override
        public List<ActivitiesSyncTaskStatusEntity> findAllNonBlocked() {
            return statuses.values().stream()
                    .filter(status -> progress.getOrDefault(status.getAthleteId(), 0) < REQUESTS_PER_ATHLETE)
                    .filter(status -> status.getTaskState() == TaskState.ACTIVE)
                    .filter(status -> status.getBlockedUntil() == null || !status.getBlockedUntil().isAfter(clock.instant()))
                    .toList();
        }

        @Override
        public long countNonBlocked() {
            return findAllNonBlocked().size();
        }

        @Override
        public Optional<ActivitiesSyncTaskStatusEntity> findByAthleteId(Long athleteId) {
            ActivitiesSyncTaskStatusEntity status = statuses.get(athleteId);
            if (status == null) {
                return Optional.empty();
            }

            if (progress.getOrDefault(athleteId, 0) >= REQUESTS_PER_ATHLETE) {
                return Optional.empty();
            }

            if (status.getTaskState() != TaskState.ACTIVE) {
                return Optional.empty();
            }

            if (status.getBlockedUntil() != null && status.getBlockedUntil().isAfter(clock.instant())) {
                return Optional.empty();
            }

            return Optional.of(status);
        }

        Optional<ActivitiesSyncTaskStatusEntity> findStatusByAthleteId(Long athleteId) {
            return Optional.ofNullable(statuses.get(athleteId));
        }

        @Override
        public <S extends ActivitiesSyncTaskStatusEntity> S save(S entity) {
            statuses.put(entity.getAthleteId(), entity);
            return entity;
        }

        @Override
        public List<ActivitiesSyncTaskStatusEntity> findAll() {
            return new ArrayList<>(statuses.values());
        }

        @Override
        public List<ActivitiesSyncTaskStatusEntity> findAllById(Iterable<SyncTaskStatusId> ids) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void flush() {
        }

        @Override
        public <S extends ActivitiesSyncTaskStatusEntity> S saveAndFlush(S entity) {
            return save(entity);
        }

        @Override
        public <S extends ActivitiesSyncTaskStatusEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
            return saveAll(entities);
        }

        @Override
        public void deleteAllInBatch(Iterable<ActivitiesSyncTaskStatusEntity> entities) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void deleteAllByIdInBatch(Iterable<SyncTaskStatusId> ids) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void deleteAllInBatch() {
            throw new UnsupportedOperationException();
        }

        @Override
        public ActivitiesSyncTaskStatusEntity getOne(SyncTaskStatusId syncTaskStatusId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public ActivitiesSyncTaskStatusEntity getById(SyncTaskStatusId syncTaskStatusId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public ActivitiesSyncTaskStatusEntity getReferenceById(SyncTaskStatusId syncTaskStatusId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends ActivitiesSyncTaskStatusEntity> List<S> saveAll(Iterable<S> entities) {
            List<S> saved = new ArrayList<>();
            for (S entity : entities) {
                save(entity);
                saved.add(entity);
            }
            return saved;
        }

        @Override
        public Optional<ActivitiesSyncTaskStatusEntity> findById(SyncTaskStatusId syncTaskStatusId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean existsById(SyncTaskStatusId syncTaskStatusId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public long count() {
            return statuses.size();
        }

        @Override
        public void deleteById(SyncTaskStatusId syncTaskStatusId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void delete(ActivitiesSyncTaskStatusEntity entity) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void deleteAllById(Iterable<? extends SyncTaskStatusId> ids) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void deleteAll(Iterable<? extends ActivitiesSyncTaskStatusEntity> entities) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void deleteAll() {
            throw new UnsupportedOperationException();
        }

        @Override
        public Page<ActivitiesSyncTaskStatusEntity> findAll(Pageable pageable) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<ActivitiesSyncTaskStatusEntity> findAll(Sort sort) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends ActivitiesSyncTaskStatusEntity> Optional<S> findOne(Example<S> example) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends ActivitiesSyncTaskStatusEntity> List<S> findAll(Example<S> example) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends ActivitiesSyncTaskStatusEntity> List<S> findAll(Example<S> example, Sort sort) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends ActivitiesSyncTaskStatusEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends ActivitiesSyncTaskStatusEntity> long count(Example<S> example) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends ActivitiesSyncTaskStatusEntity> boolean exists(Example<S> example) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends ActivitiesSyncTaskStatusEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
            throw new UnsupportedOperationException();
        }
    }

    private static final class EmptyWeightRepository implements WeightSyncTaskStatusRepository {

        @Override
        public List<WeightSyncTaskStatusEntity> findAllNonBlockedBoosted() {
            return List.of();
        }

        @Override
        public long countNonBlockedBoosted() {
            return 0;
        }

        @Override
        public Optional<WeightSyncTaskStatusEntity> findByAthleteId(Long athleteId) {
            return Optional.empty();
        }

        @Override
        public <S extends WeightSyncTaskStatusEntity> S save(S entity) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<WeightSyncTaskStatusEntity> findAll() {
            return List.of();
        }

        @Override
        public List<WeightSyncTaskStatusEntity> findAllById(Iterable<SyncTaskStatusId> ids) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void flush() {
        }

        @Override
        public <S extends WeightSyncTaskStatusEntity> S saveAndFlush(S entity) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends WeightSyncTaskStatusEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void deleteAllInBatch(Iterable<WeightSyncTaskStatusEntity> entities) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void deleteAllByIdInBatch(Iterable<SyncTaskStatusId> ids) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void deleteAllInBatch() {
            throw new UnsupportedOperationException();
        }

        @Override
        public WeightSyncTaskStatusEntity getOne(SyncTaskStatusId syncTaskStatusId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public WeightSyncTaskStatusEntity getById(SyncTaskStatusId syncTaskStatusId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public WeightSyncTaskStatusEntity getReferenceById(SyncTaskStatusId syncTaskStatusId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends WeightSyncTaskStatusEntity> List<S> saveAll(Iterable<S> entities) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<WeightSyncTaskStatusEntity> findById(SyncTaskStatusId syncTaskStatusId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean existsById(SyncTaskStatusId syncTaskStatusId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public long count() {
            return 0;
        }

        @Override
        public void deleteById(SyncTaskStatusId syncTaskStatusId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void delete(WeightSyncTaskStatusEntity entity) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void deleteAllById(Iterable<? extends SyncTaskStatusId> ids) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void deleteAll(Iterable<? extends WeightSyncTaskStatusEntity> entities) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void deleteAll() {
            throw new UnsupportedOperationException();
        }

        @Override
        public Page<WeightSyncTaskStatusEntity> findAll(Pageable pageable) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<WeightSyncTaskStatusEntity> findAll(Sort sort) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends WeightSyncTaskStatusEntity> Optional<S> findOne(Example<S> example) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends WeightSyncTaskStatusEntity> List<S> findAll(Example<S> example) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends WeightSyncTaskStatusEntity> List<S> findAll(Example<S> example, Sort sort) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends WeightSyncTaskStatusEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends WeightSyncTaskStatusEntity> long count(Example<S> example) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends WeightSyncTaskStatusEntity> boolean exists(Example<S> example) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends WeightSyncTaskStatusEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
            throw new UnsupportedOperationException();
        }
    }
}
