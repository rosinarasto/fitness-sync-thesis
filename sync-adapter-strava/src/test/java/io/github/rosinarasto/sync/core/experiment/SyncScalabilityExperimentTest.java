package io.github.rosinarasto.sync.core.experiment;

import io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink;
import io.github.rosinarasto.sync.adapter.strava.client.StravaApiClient;
import io.github.rosinarasto.sync.adapter.strava.client.StravaAuthClient;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaActivitiesCursorRepository;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import io.github.rosinarasto.sync.adapter.strava.model.response.*;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesCursorService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaTokenRefreshService;
import io.github.rosinarasto.sync.adapter.strava.service.TokenManagementService;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.StravaActivityMapper;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaRequestValidator;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaTokenValidator;
import io.github.rosinarasto.sync.adapter.strava.synctask.activities.ActivitiesFetchDetailsStep;
import io.github.rosinarasto.sync.adapter.strava.synctask.activities.ActivitiesListIdsStep;
import io.github.rosinarasto.sync.adapter.strava.synctask.activities.ActivitiesSyncLifecycle;
import io.github.rosinarasto.sync.adapter.strava.synctask.activities.ActivitiesSyncRunner;
import io.github.rosinarasto.sync.adapter.strava.synctask.activities.ActivitiesSyncTask;
import io.github.rosinarasto.sync.core.api.RateLimitService;
import io.github.rosinarasto.sync.core.config.settings.ActivitiesSyncSettings;
import io.github.rosinarasto.sync.core.config.settings.RateLimitSettings;
import io.github.rosinarasto.sync.core.config.settings.SyncScoringSettings;
import io.github.rosinarasto.sync.core.execution.SyncExecutor;
import io.github.rosinarasto.sync.core.execution.statushandler.ActivitiesSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.execution.statushandler.WeightSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.WeightSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.id.SyncTaskStatusId;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.jpa.repository.WeightSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.model.*;
import io.github.rosinarasto.sync.core.orchestration.SyncOrchestrator;
import io.github.rosinarasto.sync.core.orchestration.ratelimit.RateLimitServiceImpl;
import io.github.rosinarasto.sync.core.orchestration.registry.SyncTaskRegistry;
import io.github.rosinarasto.sync.core.orchestration.registry.SyncTaskStatusHandlerRegistry;
import io.github.rosinarasto.sync.core.policy.BackoffPolicy;
import io.github.rosinarasto.sync.core.policy.RetryPolicy;
import io.github.rosinarasto.sync.core.service.SyncScoringService;
import io.github.rosinarasto.sync.core.service.SyncTaskStatusService;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;

import java.time.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SyncScalabilityExperimentTest {

    private static final Instant START_AT = Instant.parse("2026-01-01T00:00:00Z");
    private static final int POPULATION_DAYS = 28;
    private static final int SYNC_START_OFFSET_DAYS = 14;
    private static final int RUNTIME_DAYS = 14;
    private static final Instant SYNC_START_AT = START_AT.plus(Duration.ofDays(SYNC_START_OFFSET_DAYS));
    private static final Duration EXPERIMENT_DURATION = Duration.ofDays(RUNTIME_DAYS);
    private static final Duration ACTIVITY_FRESHNESS_SLA = Duration.ofHours(24);
    private static final Duration COLD_START_JITTER_WINDOW = Duration.ofHours(24);
    private static final Duration FIRST_EMPTY_DISCOVERY_BACKOFF = Duration.ofHours(6);
    private static final Duration SECOND_EMPTY_DISCOVERY_BACKOFF = Duration.ofHours(24);
    private static final Duration REPEATED_EMPTY_DISCOVERY_BACKOFF = Duration.ofHours(72);
    private static final Duration CORE_TICK_INTERVAL = Duration.ofMinutes(1);
    private static final Duration NAIVE_TICK_INTERVAL = Duration.ofHours(1);
    private static final int STRAVA_READ_SHORT_LIMIT = 100;
    private static final int STRAVA_READ_DAILY_LIMIT = 1_000;
    private static final int NAIVE_ESTIMATED_REQUESTS_PER_ATHLETE = 2;
    private static final int SIMULATED_ACTIVITIES_PER_PAGE = 200;
    private static final Duration NAIVE_LOOK_BACK_WINDOW = ActivitiesSyncSettings.defaults().defaultLookBackWindow();
    private static final List<Integer> ATHLETE_COUNTS = List.of(10, 50, 100, 250, 500, 1000, 2000, 5000, 10000);
    private static final List<ActivityPattern> ACTIVITY_PATTERNS = List.of(
            ActivityPattern.UNIFORM_DAY,
            ActivityPattern.MORNING_PEAK,
            ActivityPattern.EVENING_PEAK,
            ActivityPattern.TWO_PEAKS
    );

    @Test
    void coldStartScheduling_canBeComparedAgainstNaivePolling_acrossUserCounts() {
        ActivityPattern pattern = ActivityPattern.TWO_PEAKS;

        List<ExperimentResult> results = ATHLETE_COUNTS.stream()
                .map(athleteCount -> runScenario(athleteCount, pattern, StartCondition.COLD_START))
                .toList();

        System.out.println(
                "scenario,athletes,day,"
                        + "core_backlog_event_total,naive_backlog_event_total,"
                        + "core_backlog_coverage_pct,naive_backlog_coverage_pct,"
                        + "core_429_total,naive_429_total,"
                        + "core_incident_windows,naive_incident_windows,"
                        + "core_post_start_event_coverage_pct,naive_post_start_event_coverage_pct,"
                        + "core_post_start_avg_delay_min,naive_post_start_avg_delay_min,"
                        + "core_synced_within_24h_pct,naive_synced_within_24h_pct,"
                        + "core_empty_page_discoveries,naive_empty_page_discoveries,"
                        + "core_persisted_only_discoveries,naive_persisted_only_discoveries,"
                        + "core_no_activity_today_checks,naive_no_activity_today_checks,"
                        + "core_future_activity_today_checks,naive_future_activity_today_checks,"
                        + "core_inactive_requests,naive_inactive_requests"
        );
        for (ExperimentResult result : results) {
            for (DailyMetrics coreDay : comparableDailyMetrics(result.core())) {
                DailyMetrics naiveDay = result.naive().day(coreDay.dayIndex());
                System.out.printf(
                        "%s,%d,%d,%d,%d,%.2f,%.2f,%d,%d,%d,%d,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d%n",
                        result.activityPattern().csvValue(),
                        result.athleteCount(),
                        coreDay.dayIndex() + 1,
                        result.core().backlogEventsTotal(),
                        result.naive().backlogEventsTotal(),
                        result.core().backlogEventCoveragePercent(),
                        result.naive().backlogEventCoveragePercent(),
                        coreDay.rateLimitExceededCount(),
                        naiveDay.rateLimitExceededCount(),
                        coreDay.rateLimitIncidentWindows(),
                        naiveDay.rateLimitIncidentWindows(),
                        coreDay.eventCoveragePercent(),
                        naiveDay.eventCoveragePercent(),
                        coreDay.averageActivitySyncDelayMinutes(),
                        naiveDay.averageActivitySyncDelayMinutes(),
                        coreDay.syncedWithin24hPercent(),
                        naiveDay.syncedWithin24hPercent(),
                        coreDay.emptyPageDiscoveries(),
                        naiveDay.emptyPageDiscoveries(),
                        coreDay.persistedOnlyDiscoveries(),
                        naiveDay.persistedOnlyDiscoveries(),
                        coreDay.noActivityTodayChecks(),
                        naiveDay.noActivityTodayChecks(),
                        coreDay.futureActivityTodayChecks(),
                        naiveDay.futureActivityTodayChecks(),
                        coreDay.inactiveRequests(),
                        naiveDay.inactiveRequests()
                );
            }

            assertTrue(result.core().rateLimitExceededCount() >= 0);
            assertTrue(result.naive().rateLimitExceededCount() >= 0);
            assertTrue(result.core().eventCoveragePercent() >= 0.0 && result.core().eventCoveragePercent() <= 100.0);
            assertTrue(result.naive().eventCoveragePercent() >= 0.0 && result.naive().eventCoveragePercent() <= 100.0);
            assertTrue(result.core().activityEventsTotal() == result.naive().activityEventsTotal());
        }

        assertTrue(findResult(results, 10, pattern, StartCondition.COLD_START).athleteCount() == 10);
        assertTrue(findResult(results, 1000, pattern, StartCondition.COLD_START).athleteCount() == 1000);
        assertTrue(findResult(results, 2000, pattern, StartCondition.COLD_START).athleteCount() == 2000);
    }

    @Test
    void coldStartScheduling_canBeComparedAgainstNaivePolling_acrossActivityPatterns() {
        int athleteCount = 1000;

        List<ExperimentResult> results = ACTIVITY_PATTERNS.stream()
                .map(pattern -> runScenario(athleteCount, pattern, StartCondition.COLD_START))
                .toList();

        System.out.println(
                "pattern,athletes,day,"
                        + "core_backlog_event_total,naive_backlog_event_total,"
                        + "core_backlog_coverage_pct,naive_backlog_coverage_pct,"
                        + "core_post_start_event_total,naive_post_start_event_total,"
                        + "core_post_start_event_coverage_pct,naive_post_start_event_coverage_pct,"
                        + "core_post_start_avg_delay_min,naive_post_start_avg_delay_min"
        );
        for (ExperimentResult result : results) {
            for (DailyMetrics coreDay : comparableDailyMetrics(result.core())) {
                DailyMetrics naiveDay = result.naive().day(coreDay.dayIndex());
                System.out.printf(
                        "%s,%d,%d,%d,%d,%.2f,%.2f,%d,%d,%.2f,%.2f,%.2f,%.2f%n",
                        result.activityPattern().csvValue(),
                        result.athleteCount(),
                        coreDay.dayIndex() + 1,
                        result.core().backlogEventsTotal(),
                        result.naive().backlogEventsTotal(),
                        result.core().backlogEventCoveragePercent(),
                        result.naive().backlogEventCoveragePercent(),
                        coreDay.activityEventsTotal(),
                        naiveDay.activityEventsTotal(),
                        coreDay.eventCoveragePercent(),
                        naiveDay.eventCoveragePercent(),
                        coreDay.averageActivitySyncDelayMinutes(),
                        naiveDay.averageActivitySyncDelayMinutes()
                );
            }

            assertTrue(result.core().activityEventsTotal() == result.naive().activityEventsTotal());
            assertTrue(result.core().eventCoveragePercent() >= 0.0 && result.core().eventCoveragePercent() <= 100.0);
            assertTrue(result.naive().eventCoveragePercent() >= 0.0 && result.naive().eventCoveragePercent() <= 100.0);
        }
    }

    private int lastComparableDayIndex() {
        return RUNTIME_DAYS - 2;
    }

    private List<DailyMetrics> comparableDailyMetrics(SimulationOutcome outcome) {
        return outcome.dailyMetrics().subList(0, lastComparableDayIndex() + 1);
    }

    @Test
    void steadyStateScheduling_canBeComparedAgainstNaivePolling_acrossUserCounts() {
        ActivityPattern pattern = ActivityPattern.TWO_PEAKS;

        List<ExperimentResult> results = ATHLETE_COUNTS.stream()
                .map(athleteCount -> runScenario(athleteCount, pattern, StartCondition.STEADY_STATE))
                .toList();

        System.out.println(
                "start_mode,scenario,athletes,day,"
                        + "core_backlog_event_total,naive_backlog_event_total,"
                        + "core_backlog_coverage_pct,naive_backlog_coverage_pct,"
                        + "core_429_total,naive_429_total,"
                        + "core_incident_windows,naive_incident_windows,"
                        + "core_post_start_event_coverage_pct,naive_post_start_event_coverage_pct,"
                        + "core_post_start_avg_delay_min,naive_post_start_avg_delay_min,"
                        + "core_synced_within_24h_pct,naive_synced_within_24h_pct,"
                        + "core_empty_page_discoveries,naive_empty_page_discoveries,"
                        + "core_persisted_only_discoveries,naive_persisted_only_discoveries,"
                        + "core_no_activity_today_checks,naive_no_activity_today_checks,"
                        + "core_future_activity_today_checks,naive_future_activity_today_checks,"
                        + "core_inactive_requests,naive_inactive_requests"
        );
        for (ExperimentResult result : results) {
            for (DailyMetrics coreDay : comparableDailyMetrics(result.core())) {
                DailyMetrics naiveDay = result.naive().day(coreDay.dayIndex());
                System.out.printf(
                        "%s,%s,%d,%d,%d,%d,%.2f,%.2f,%d,%d,%d,%d,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d%n",
                        result.startCondition().csvValue(),
                        result.activityPattern().csvValue(),
                        result.athleteCount(),
                        coreDay.dayIndex() + 1,
                        result.core().backlogEventsTotal(),
                        result.naive().backlogEventsTotal(),
                        result.core().backlogEventCoveragePercent(),
                        result.naive().backlogEventCoveragePercent(),
                        coreDay.rateLimitExceededCount(),
                        naiveDay.rateLimitExceededCount(),
                        coreDay.rateLimitIncidentWindows(),
                        naiveDay.rateLimitIncidentWindows(),
                        coreDay.eventCoveragePercent(),
                        naiveDay.eventCoveragePercent(),
                        coreDay.averageActivitySyncDelayMinutes(),
                        naiveDay.averageActivitySyncDelayMinutes(),
                        coreDay.syncedWithin24hPercent(),
                        naiveDay.syncedWithin24hPercent(),
                        coreDay.emptyPageDiscoveries(),
                        naiveDay.emptyPageDiscoveries(),
                        coreDay.persistedOnlyDiscoveries(),
                        naiveDay.persistedOnlyDiscoveries(),
                        coreDay.noActivityTodayChecks(),
                        naiveDay.noActivityTodayChecks(),
                        coreDay.futureActivityTodayChecks(),
                        naiveDay.futureActivityTodayChecks(),
                        coreDay.inactiveRequests(),
                        naiveDay.inactiveRequests()
                );
            }

            assertTrue(result.core().rateLimitExceededCount() >= 0);
            assertTrue(result.naive().rateLimitExceededCount() >= 0);
            assertTrue(result.core().activityEventsTotal() == result.naive().activityEventsTotal());
        }

        assertTrue(findResult(results, 10, pattern, StartCondition.STEADY_STATE).athleteCount() == 10);
    }

    private ExperimentResult runScenario(int athleteCount, ActivityPattern pattern, StartCondition startCondition) {
        AthletePopulation corePopulation = createColdStartPopulation(athleteCount, pattern);
        AthletePopulation naivePopulation = createColdStartPopulation(athleteCount, pattern);
        SimulationOutcome core = runCoreStrategy(corePopulation, startCondition);
        SimulationOutcome naive = runNaiveStrategy(naivePopulation, startCondition);
        return new ExperimentResult(athleteCount, pattern, startCondition, core, naive);
    }

    private SimulationOutcome runCoreStrategy(AthletePopulation population, StartCondition startCondition) {
        SimulationRuntime runtime = createSimulationRuntime(population, startCondition);

        SyncScoringService scoringService = new SyncScoringService(runtime.clock(), SyncScoringSettings.defaults());
        SyncTaskStatusService statusService = new SyncTaskStatusService(runtime.activitiesRepository(), runtime.weightRepository());
        SyncTaskRegistry taskRegistry = new SyncTaskRegistry(List.of(runtime.activitiesTask()));
        SyncTaskStatusHandlerRegistry handlerRegistry = new SyncTaskStatusHandlerRegistry(List.of(runtime.activitiesHandler(), runtime.weightHandler()));
        SyncOrchestrator orchestrator = new SyncOrchestrator(scoringService, statusService, runtime.rateLimitService(), taskRegistry, handlerRegistry);
        SyncExecutor executor = new SyncExecutor(runtime.clock(), new BackoffPolicy(), new RetryPolicy());

        Instant endAt = SYNC_START_AT.plus(EXPERIMENT_DURATION);
        while (runtime.clock().instant().isBefore(endAt)) {
            runtime.executionStats().resetTick();

            List<ExecutableSyncCandidate> candidates = orchestrator.computeCandidates(CORE_TICK_INTERVAL);
            for (ExecutableSyncCandidate candidate : candidates) {
                executor.execute(candidate);
            }

            runtime.executionStats().finishTick(runtime.clock().instant());
            runtime.clock().advance(CORE_TICK_INTERVAL);
        }

        return createSimulationOutcome(runtime.executionStats(), runtime.activitiesRepository());
    }

    private SimulationOutcome runNaiveStrategy(AthletePopulation population, StartCondition startCondition) {
        SimulationRuntime runtime = createSimulationRuntime(population, startCondition);
        int batchSize = naiveAthleteBatchSize();
        List<Long> athleteIds = createAthleteIds(population.athleteCount());
        int nextAthleteIndex = 0;
        Instant endAt = SYNC_START_AT.plus(EXPERIMENT_DURATION);

        while (runtime.clock().instant().isBefore(endAt)) {
            runtime.executionStats().resetTick();

            int processed = 0;
            int scanned = 0;
            int maxPerTick = Math.min(batchSize, athleteIds.size());
            while (processed < maxPerTick && scanned < athleteIds.size()) {
                Long athleteId = athleteIds.get(nextAthleteIndex);
                nextAthleteIndex = nextRoundRobinIndex(nextAthleteIndex, athleteIds.size());
                scanned++;

                executeNaivePoll(runtime, athleteId);
                processed++;
            }

            runtime.executionStats().finishTick(runtime.clock().instant());
            runtime.clock().advance(NAIVE_TICK_INTERVAL);
        }

        return createSimulationOutcome(runtime.executionStats(), runtime.activitiesRepository());
    }

    private void executeNaivePoll(SimulationRuntime runtime, Long athleteId) {
        String accessToken = "token-" + athleteId;
        int pageNumber = 1;

        while (true) {
            StravaActivitiesResponse[] page;
            try {
                page = runtime.apiClient().getActivitiesForAthlete(
                        accessToken,
                        pageNumber,
                        NAIVE_LOOK_BACK_WINDOW,
                        null,
                        false
                );
            } catch (io.github.rosinarasto.sync.core.exception.RateLimitExceededException ignored) {
                return;
            }

            List<Long> ids = Arrays.stream(page)
                    .map(StravaActivitiesResponse::id)
                    .toList();
            Set<Long> existingIds = runtime.dataSink().findExistingActivityIds(athleteId, ids);

            for (Long activityId : ids) {
                if (existingIds.contains(activityId)) {
                    continue;
                }

                try {
                    var activity = runtime.apiClient().fetchActivity(accessToken, activityId);
                    runtime.dataSink().persistActivity(
                            athleteId,
                            runtime.activityMapper().toDto(activity),
                            false
                    );
                } catch (io.github.rosinarasto.sync.core.exception.RateLimitExceededException ignored) {
                    return;
                }
            }

            if (page.length < SIMULATED_ACTIVITIES_PER_PAGE) {
                return;
            }

            pageNumber++;
        }
    }

    private SimulationRuntime createSimulationRuntime(AthletePopulation population, StartCondition startCondition) {
        MutableClock clock = new MutableClock(SYNC_START_AT, ZoneOffset.UTC);
        InMemoryActivitiesRepository activitiesRepository = new InMemoryActivitiesRepository(createStatuses(population, startCondition), population, clock);
        EmptyWeightRepository weightRepository = new EmptyWeightRepository();
        ActivitiesSyncTaskStatusHandler activitiesHandler = new ActivitiesSyncTaskStatusHandler(activitiesRepository);
        WeightSyncTaskStatusHandler weightHandler = new WeightSyncTaskStatusHandler(weightRepository);
        ExecutionStats executionStats = new ExecutionStats();
        SimulatedStravaReadBudget budget = new SimulatedStravaReadBudget(clock, STRAVA_READ_SHORT_LIMIT, STRAVA_READ_DAILY_LIMIT);
        RateLimitService rateLimitService = new RateLimitServiceImpl(clock, RateLimitSettings.defaults());

        InMemoryStravaTokenRepository tokenRepository = new InMemoryStravaTokenRepository(createTokens(population.athleteCount(), clock));
        InMemoryStravaActivitiesCursorRepository cursorRepository = new InMemoryStravaActivitiesCursorRepository();
        StravaActivitiesCursorService cursorService = new StravaActivitiesCursorService(cursorRepository, clock);
        FakeStravaDataSink dataSink = new FakeStravaDataSink(population, clock, startCondition);
        FakeStravaApiClient apiClient = new FakeStravaApiClient(population, dataSink, budget, executionStats, rateLimitService, clock);
        StravaActivityMapper activityMapper = Mappers.getMapper(StravaActivityMapper.class);
        StravaTokenValidator tokenValidator = new StravaTokenValidator();
        StravaRequestValidator requestValidator = new StravaRequestValidator();
        StravaActivitiesService activitiesService = new StravaActivitiesService(apiClient, activityMapper, tokenValidator, requestValidator);
        ActivitiesSyncLifecycle lifecycle = new ActivitiesSyncLifecycle(activitiesHandler, cursorService);
        ActivitiesListIdsStep listIdsStep = new ActivitiesListIdsStep(activitiesService, dataSink, lifecycle, clock);
        ActivitiesFetchDetailsStep fetchDetailsStep = new ActivitiesFetchDetailsStep(activitiesService, dataSink, lifecycle);
        ActivitiesSyncRunner runner = new ActivitiesSyncRunner(listIdsStep, fetchDetailsStep);
        StravaTokenRefreshService refreshService = new StravaTokenRefreshService(new FakeStravaAuthClient(clock), tokenValidator);
        TokenManagementService tokenManagementService = new TokenManagementService(tokenRepository, refreshService, clock);
        ActivitiesSyncTask activitiesTask = new ActivitiesSyncTask(
                tokenManagementService,
                ActivitiesSyncSettings.defaults(),
                activitiesHandler,
                tokenRepository,
                cursorService,
                runner
        );

        return new SimulationRuntime(
                clock,
                activitiesRepository,
                weightRepository,
                activitiesHandler,
                weightHandler,
                executionStats,
                activitiesTask,
                rateLimitService,
                apiClient,
                dataSink,
                activityMapper
        );
    }

    private List<StravaTokenEntity> createTokens(int athleteCount, Clock clock) {
        List<StravaTokenEntity> tokens = new ArrayList<>();
        Instant expiresAt = clock.instant().plus(Duration.ofDays(365));
        for (long athleteId = 1; athleteId <= athleteCount; athleteId++) {
            tokens.add(new StravaTokenEntity(athleteId, "token-" + athleteId, "refresh-" + athleteId, expiresAt));
        }
        return tokens;
    }

    private SimulationOutcome createSimulationOutcome(ExecutionStats executionStats, InMemoryActivitiesRepository activitiesRepository) {
        List<DailyMetrics> dailyMetrics = new ArrayList<>();
        for (int dayIndex = 0; dayIndex < RUNTIME_DAYS; dayIndex++) {
            int activityEventsTotal = activitiesRepository.activityEventsTotal(dayIndex);
            int activityEventsSynced = activitiesRepository.activityEventsSynced(dayIndex);
            double eventCoveragePercent = activityEventsTotal == 0 ? 0.0 : activityEventsSynced * 100.0 / activityEventsTotal;
            dailyMetrics.add(new DailyMetrics(
                    dayIndex,
                    executionStats.totalRequests(dayIndex),
                    executionStats.inactiveRequests(dayIndex),
                    executionStats.emptyPageDiscoveries(dayIndex),
                    executionStats.persistedOnlyDiscoveries(dayIndex),
                    executionStats.noActivityTodayChecks(dayIndex),
                    executionStats.futureActivityTodayChecks(dayIndex),
                    executionStats.rateLimitExceededCount(dayIndex),
                    executionStats.rateLimitIncidentWindows(dayIndex),
                    activityEventsTotal,
                    activityEventsSynced,
                    eventCoveragePercent,
                    activitiesRepository.averageActivitySyncDelayMinutes(dayIndex),
                    activitiesRepository.syncedWithin24hPercent(dayIndex)
            ));
        }

        int lastComparableDayIndex = lastComparableDayIndex();
        int activityEventsTotal = dailyMetrics.stream()
                .filter(day -> day.dayIndex() <= lastComparableDayIndex)
                .mapToInt(DailyMetrics::activityEventsTotal)
                .sum();
        int activityEventsSynced = dailyMetrics.stream()
                .filter(day -> day.dayIndex() <= lastComparableDayIndex)
                .mapToInt(DailyMetrics::activityEventsSynced)
                .sum();
        double eventCoveragePercent = activityEventsTotal == 0 ? 0.0 : activityEventsSynced * 100.0 / activityEventsTotal;
        int backlogEventsTotal = activitiesRepository.backlogEventsTotal();
        int backlogEventsSynced = activitiesRepository.backlogEventsSynced();
        double backlogEventCoveragePercent = backlogEventsTotal == 0 ? 0.0 : backlogEventsSynced * 100.0 / backlogEventsTotal;

        return new SimulationOutcome(
                executionStats.totalRequests(),
                executionStats.inactiveRequests(),
                executionStats.emptyPageDiscoveries(),
                executionStats.persistedOnlyDiscoveries(),
                executionStats.noActivityTodayChecks(),
                executionStats.futureActivityTodayChecks(),
                executionStats.rateLimitExceededCount(),
                executionStats.rateLimitIncidentWindows(),
                backlogEventsTotal,
                backlogEventsSynced,
                backlogEventCoveragePercent,
                activityEventsTotal,
                activityEventsSynced,
                eventCoveragePercent,
                activitiesRepository.averageActivitySyncDelayMinutesUpTo(lastComparableDayIndex),
                activitiesRepository.syncedWithin24hPercentUpTo(lastComparableDayIndex),
                dailyMetrics
        );
    }

    private AthletePopulation createColdStartPopulation(int athleteCount, ActivityPattern pattern) {
        Map<Long, AthleteProfile> profilesByAthleteId = assignProfiles(athleteCount);
        Map<Long, List<ActivityEvent>> eventsByAthleteId = new LinkedHashMap<>();
        long nextEventId = 1L;

        for (long athleteId = 1; athleteId <= athleteCount; athleteId++) {
            AthleteProfile profile = profilesByAthleteId.get(athleteId);
            List<ActivityEvent> events = new ArrayList<>();

            for (int dayIndex = 0; dayIndex < POPULATION_DAYS; dayIndex++) {
                int eventCount = profile.eventCountForDay(athleteId, dayIndex);
                Instant dayStart = START_AT.plus(Duration.ofDays(dayIndex));

                for (int eventOrdinal = 0; eventOrdinal < eventCount; eventOrdinal++) {
                    double ratio = deterministicRatio(athleteId, dayIndex, eventOrdinal + 1);
                    Instant availableAt = pattern.availableAt(dayStart, ratio);
                    events.add(new ActivityEvent(nextEventId++, athleteId, dayIndex, availableAt));
                }
            }

            events.sort(Comparator.comparing(ActivityEvent::availableAt));
            eventsByAthleteId.put(athleteId, events);
        }

        return new AthletePopulation(athleteCount, pattern, profilesByAthleteId, eventsByAthleteId);
    }

    private Map<Long, AthleteProfile> assignProfiles(int athleteCount) {
        Map<Long, AthleteProfile> profiles = new LinkedHashMap<>();
        List<AthleteProfile> orderedProfiles = AthleteProfile.orderedProfiles();
        List<AthleteProfile> assignedProfiles = new ArrayList<>();

        int assigned = 0;
        for (int profileIndex = 0; profileIndex < orderedProfiles.size(); profileIndex++) {
            AthleteProfile profile = orderedProfiles.get(profileIndex);
            int profileCount;
            if (profileIndex == orderedProfiles.size() - 1) {
                profileCount = athleteCount - assigned;
            } else {
                profileCount = (int) Math.floor(profile.populationShare() * athleteCount);
                assigned += profileCount;
            }

            for (int i = 0; i < profileCount; i++) {
                assignedProfiles.add(profile);
            }
        }

        while (assignedProfiles.size() < athleteCount) {
            assignedProfiles.add(AthleteProfile.ULTRA_HIGH);
        }

        List<Long> athleteIds = new ArrayList<>();
        for (long athleteId = 1; athleteId <= athleteCount; athleteId++) {
            athleteIds.add(athleteId);
        }
        athleteIds.sort(Comparator.comparingLong(this::deterministicAthleteOrderKey));

        for (int i = 0; i < athleteIds.size(); i++) {
            profiles.put(athleteIds.get(i), assignedProfiles.get(i));
        }

        return profiles;
    }

    private long deterministicAthleteOrderKey(long athleteId) {
        long mixed = athleteId * 1_103_515_245L + 0x9E3779B97F4A7C15L;
        return mixed ^ (mixed >>> 33);
    }

    private List<ActivitiesSyncTaskStatusEntity> createStatuses(AthletePopulation population, StartCondition startCondition) {
        List<ActivitiesSyncTaskStatusEntity> statuses = new ArrayList<>();
        for (long athleteId = 1; athleteId <= population.athleteCount(); athleteId++) {
            ActivitiesSyncTaskStatusEntity status = new ActivitiesSyncTaskStatusEntity(athleteId);
            initializeStatus(status, athleteId, population.profileOf(athleteId), startCondition);
            statuses.add(status);
        }
        return statuses;
    }

    private void initializeStatus(
            ActivitiesSyncTaskStatusEntity status,
            long athleteId,
            AthleteProfile profile,
            StartCondition startCondition
    ) {
        if (startCondition == StartCondition.COLD_START) {
            status.setLastAttemptAt(SYNC_START_AT.minus(coldStartJitter(athleteId)));
            return;
        }

        Instant recentSuccess = SYNC_START_AT.minus(Duration.ofHours(12));
        status.setLastSuccessAt(recentSuccess);
        status.setLastAttemptAt(recentSuccess);
        status.setLastDiscoveryAt(recentSuccess);
        status.setFetchedUntil(recentSuccess);

        if (profile == AthleteProfile.INACTIVE) {
            replayEmptyDiscovery(status, SYNC_START_AT.minus(Duration.ofHours(30)));
            replayEmptyDiscovery(status, SYNC_START_AT.minus(Duration.ofHours(6)));
        }
    }

    private void replayEmptyDiscovery(ActivitiesSyncTaskStatusEntity status, Instant discoveredAt) {
        status.setLastAttemptAt(discoveredAt);
        status.markDiscoveryEmpty(discoveredAt, discoveredAt.plus(discoveryBackoff(status.getConsecutiveEmptyDiscoveries() + 1)));
        status.setLastSuccessAt(discoveredAt);
        if (status.getNextBlockedUntilHint() != null) {
            status.setBlockedUntil(status.getNextBlockedUntilHint());
            status.clearNextBlockedUntilHint();
        }
    }

    private static Duration discoveryBackoff(int consecutiveEmptyDiscoveries) {
        if (consecutiveEmptyDiscoveries <= 1) {
            return FIRST_EMPTY_DISCOVERY_BACKOFF;
        }
        if (consecutiveEmptyDiscoveries == 2) {
            return SECOND_EMPTY_DISCOVERY_BACKOFF;
        }
        return REPEATED_EMPTY_DISCOVERY_BACKOFF;
    }

    private Duration coldStartJitter(long athleteId) {
        double ratio = deterministicRatio(athleteId, SYNC_START_OFFSET_DAYS, 97);
        return ActivityPattern.scaleDuration(COLD_START_JITTER_WINDOW, ratio);
    }

    private List<Long> createAthleteIds(int athleteCount) {
        List<Long> athleteIds = new ArrayList<>();
        for (long athleteId = 1; athleteId <= athleteCount; athleteId++) {
            athleteIds.add(athleteId);
        }
        return athleteIds;
    }

    private int nextRoundRobinIndex(int currentIndex, int size) {
        if (size <= 0) {
            return 0;
        }
        return (currentIndex + 1) % size;
    }

    private int naiveAthleteBatchSize() {
        int dailyRequestBudgetPerHour = STRAVA_READ_DAILY_LIMIT / 24;
        int requestBudgetPerHour = Math.min(STRAVA_READ_SHORT_LIMIT, dailyRequestBudgetPerHour);
        return Math.max(1, (int) Math.round(requestBudgetPerHour * 1.0 / NAIVE_ESTIMATED_REQUESTS_PER_ATHLETE));
    }

    private double deterministicRatio(long athleteId, int dayIndex, int salt) {
        long mixed = athleteId * 1_103_515_245L + dayIndex * 12_345L + salt * 2_654_435_761L;
        long normalized = Math.floorMod(mixed ^ (mixed >>> 16), 1_000_000L);
        return normalized / 1_000_000.0;
    }

    private ExperimentResult findResult(List<ExperimentResult> results, int athleteCount, ActivityPattern pattern, StartCondition startCondition) {
        return results.stream()
                .filter(result -> result.athleteCount() == athleteCount)
                .filter(result -> result.activityPattern() == pattern)
                .filter(result -> result.startCondition() == startCondition)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Missing experiment result for athletes=" + athleteCount + " pattern=" + pattern + " start=" + startCondition
                ));
    }

    private record ExperimentResult(
            int athleteCount,
            ActivityPattern activityPattern,
            StartCondition startCondition,
            SimulationOutcome core,
            SimulationOutcome naive
    ) {}

    private record SimulationOutcome(
            int totalRequests,
            int inactiveRequests,
            int emptyPageDiscoveries,
            int persistedOnlyDiscoveries,
            int noActivityTodayChecks,
            int futureActivityTodayChecks,
            int rateLimitExceededCount,
            int rateLimitIncidentWindows,
            int backlogEventsTotal,
            int backlogEventsSynced,
            double backlogEventCoveragePercent,
            int activityEventsTotal,
            int activityEventsSynced,
            double eventCoveragePercent,
            double averageActivitySyncDelayMinutes,
            double syncedWithin24hPercent,
            List<DailyMetrics> dailyMetrics
    ) {
        DailyMetrics day(int dayIndex) {
            return dailyMetrics.get(dayIndex);
        }
    }

    private record SimulationRuntime(
            MutableClock clock,
            InMemoryActivitiesRepository activitiesRepository,
            EmptyWeightRepository weightRepository,
            ActivitiesSyncTaskStatusHandler activitiesHandler,
            WeightSyncTaskStatusHandler weightHandler,
            ExecutionStats executionStats,
            ActivitiesSyncTask activitiesTask,
            RateLimitService rateLimitService,
            StravaApiClient apiClient,
            StravaDataSink dataSink,
            StravaActivityMapper activityMapper
    ) {}

    private record DailyMetrics(
            int dayIndex,
            int totalRequests,
            int inactiveRequests,
            int emptyPageDiscoveries,
            int persistedOnlyDiscoveries,
            int noActivityTodayChecks,
            int futureActivityTodayChecks,
            int rateLimitExceededCount,
            int rateLimitIncidentWindows,
            int activityEventsTotal,
            int activityEventsSynced,
            double eventCoveragePercent,
            double averageActivitySyncDelayMinutes,
            double syncedWithin24hPercent
    ) {}

    private enum AthleteProfile {
        INACTIVE(0.30) {
            @Override
            int eventCountForDay(long athleteId, int dayIndex) {
                return 0;
            }
        },
        LOW(0.30) {
            @Override
            int eventCountForDay(long athleteId, int dayIndex) {
                return hitProbability(athleteId, dayIndex, 0.20) ? 1 : 0;
            }
        },
        MEDIUM(0.25) {
            @Override
            int eventCountForDay(long athleteId, int dayIndex) {
                return hitProbability(athleteId, dayIndex, 0.50) ? 1 : 0;
            }
        },
        HIGH(0.13) {
            @Override
            int eventCountForDay(long athleteId, int dayIndex) {
                return hitProbability(athleteId, dayIndex, 0.85) ? 1 : 0;
            }
        },
        ULTRA_HIGH(0.02) {
            @Override
            int eventCountForDay(long athleteId, int dayIndex) {
                return 2 + deterministicInt(athleteId, dayIndex, 17, 3);
            }
        };

        private final double populationShare;

        AthleteProfile(double populationShare) {
            this.populationShare = populationShare;
        }

        abstract int eventCountForDay(long athleteId, int dayIndex);

        double populationShare() {
            return populationShare;
        }

        static List<AthleteProfile> orderedProfiles() {
            return List.of(INACTIVE, LOW, MEDIUM, HIGH, ULTRA_HIGH);
        }

        static boolean hitProbability(long athleteId, int dayIndex, double probability) {
            return deterministicInt(athleteId, dayIndex, 11, 10_000) < (int) Math.round(probability * 10_000);
        }

        static int deterministicInt(long athleteId, int dayIndex, int salt, int boundExclusive) {
            long mixed = athleteId * 48_271L + dayIndex * 69_621L + salt * 1_048_573L;
            return (int) Math.floorMod(mixed ^ (mixed >>> 13), boundExclusive);
        }
    }

    private record AthletePopulation(
            int athleteCount,
            ActivityPattern activityPattern,
            Map<Long, AthleteProfile> profilesByAthleteId,
            Map<Long, List<ActivityEvent>> eventsByAthleteId
    ) {
        AthleteProfile profileOf(Long athleteId) {
            return profilesByAthleteId.get(athleteId);
        }

        List<ActivityEvent> eventsOf(Long athleteId) {
            return eventsByAthleteId.getOrDefault(athleteId, List.of());
        }

        boolean hasFutureActivityToday(Long athleteId, Instant now) {
            Instant dayStart = now.atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC);
            Instant nextDayStart = dayStart.plus(Duration.ofDays(1));
            return eventsOf(athleteId).stream()
                    .filter(event -> !event.availableAt().isBefore(dayStart))
                    .filter(event -> event.availableAt().isBefore(nextDayStart))
                    .anyMatch(event -> event.availableAt().isAfter(now));
        }

        Optional<ActivityEvent> eventById(Long eventId) {
            return eventsByAthleteId.values().stream()
                    .flatMap(List::stream)
                    .filter(event -> Objects.equals(event.eventId(), eventId))
                    .findFirst();
        }
    }

    private enum ActivityPattern {
        UNIFORM_DAY("uniform_day") {
            @Override
            Instant availableAt(Instant dayStart, double ratio) {
                return dayStart.plus(scaleDuration(Duration.ofDays(1), ratio));
            }
        },
        MORNING_PEAK("morning_peak") {
            @Override
            Instant availableAt(Instant dayStart, double ratio) {
                if (ratio <= 0.7) {
                    return dayStart.plus(Duration.ofHours(6)).plus(scaleDuration(Duration.ofHours(4), ratio / 0.7));
                }
                return dayStart.plus(Duration.ofHours(10)).plus(scaleDuration(Duration.ofHours(14), (ratio - 0.7) / 0.3));
            }
        },
        EVENING_PEAK("evening_peak") {
            @Override
            Instant availableAt(Instant dayStart, double ratio) {
                if (ratio <= 0.3) {
                    return dayStart.plus(scaleDuration(Duration.ofHours(16), ratio / 0.3));
                }
                return dayStart.plus(Duration.ofHours(16)).plus(scaleDuration(Duration.ofHours(6), (ratio - 0.3) / 0.7));
            }
        },
        TWO_PEAKS("two_peaks") {
            @Override
            Instant availableAt(Instant dayStart, double ratio) {
                if (ratio <= 0.5) {
                    return dayStart.plus(Duration.ofHours(6)).plus(scaleDuration(Duration.ofHours(4), ratio / 0.5));
                }
                return dayStart.plus(Duration.ofHours(17)).plus(scaleDuration(Duration.ofHours(4), (ratio - 0.5) / 0.5));
            }
        };

        private final String csvValue;

        ActivityPattern(String csvValue) {
            this.csvValue = csvValue;
        }

        abstract Instant availableAt(Instant dayStart, double ratio);

        String csvValue() {
            return csvValue;
        }

        static Duration scaleDuration(Duration duration, double ratio) {
            double clampedRatio = Math.max(0.0, Math.min(1.0, ratio));
            return Duration.ofSeconds((long) Math.floor(duration.getSeconds() * clampedRatio));
        }
    }

    private enum StartCondition {
        COLD_START("cold_start"),
        STEADY_STATE("steady_state");

        private final String csvValue;

        StartCondition(String csvValue) {
            this.csvValue = csvValue;
        }

        String csvValue() {
            return csvValue;
        }
    }

    private static final class FakeStravaApiClient implements StravaApiClient {

        private final AthletePopulation population;
        private final FakeStravaDataSink dataSink;
        private final SimulatedStravaReadBudget budget;
        private final ExecutionStats executionStats;
        private final RateLimitService rateLimitService;
        private final Clock clock;

        private FakeStravaApiClient(
                AthletePopulation population,
                FakeStravaDataSink dataSink,
                SimulatedStravaReadBudget budget,
                ExecutionStats executionStats,
                RateLimitService rateLimitService,
                Clock clock
        ) {
            this.population = population;
            this.dataSink = dataSink;
            this.budget = budget;
            this.executionStats = executionStats;
            this.rateLimitService = rateLimitService;
            this.clock = clock;
        }

        @Override
        public StravaActivitiesResponse[] getActivitiesForAthlete(
                String accessToken,
                int pageNumber,
                Duration lookBackWindow,
                Instant fetchedUntil,
                boolean isUpdate
        ) {
            consumeOrThrow();
            long athleteId = athleteIdFromToken(accessToken);
            Instant now = clock.instant();
            Instant after = resolveAfter(now, lookBackWindow, fetchedUntil, isUpdate);
            List<ActivityEvent> visibleEvents = population.eventsOf(athleteId).stream()
                    .filter(event -> !event.availableAt().isAfter(now))
                    .filter(event -> !event.availableAt().isBefore(after))
                    .sorted(Comparator.comparing(ActivityEvent::availableAt).reversed())
                    .toList();

            int fromIndex = Math.max(0, (pageNumber - 1) * SIMULATED_ACTIVITIES_PER_PAGE);
            List<ActivityEvent> pageEvents = fromIndex >= visibleEvents.size()
                    ? List.of()
                    : visibleEvents.subList(fromIndex, Math.min(visibleEvents.size(), fromIndex + SIMULATED_ACTIVITIES_PER_PAGE));

            List<Long> pageIds = pageEvents.stream().map(ActivityEvent::eventId).toList();
            boolean activeDataPresent = isUpdate
                    ? !pageIds.isEmpty()
                    : pageIds.stream().anyMatch(eventId -> !dataSink.isPersisted(athleteId, eventId));
            boolean emptyPage = pageIds.isEmpty();
            boolean persistedOnly = !emptyPage && !activeDataPresent;
            boolean futureActivityToday = emptyPage && population.hasFutureActivityToday(athleteId, now);
            boolean noActivityToday = emptyPage && !futureActivityToday;

            executionStats.recordRequest(now, activeDataPresent, emptyPage, persistedOnly, noActivityToday, futureActivityToday);
            rateLimitService.update(budget.snapshot());

            return pageEvents.stream()
                    .map(event -> new StravaActivitiesResponse(event.eventId(), event.availableAt().toString()))
                    .toArray(StravaActivitiesResponse[]::new);
        }

        @Override
        public StravaActivityResponse fetchActivity(String accessToken, Long id) {
            consumeOrThrow();
            ActivityEvent event = population.eventById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown activityId=" + id));
            Instant now = clock.instant();
            executionStats.recordRequest(now, true, false, false, false, false);
            rateLimitService.update(budget.snapshot());

            String instant = event.availableAt().toString();
            String localDateTime = event.availableAt().atZone(ZoneOffset.UTC).toLocalDateTime().toString();
            return new StravaActivityResponse(id, 100.0, instant, localDateTime, "Run", 1000.0, 10.0, 3.5, 5.0, 1800.0);
        }

        @Override
        public StravaAthleteWeightResponse fetchAthleteWeight(String accessToken) {
            consumeOrThrow();
            executionStats.recordRequest(clock.instant(), true, false, false, false, false);
            rateLimitService.update(budget.snapshot());
            return new StravaAthleteWeightResponse(70.0);
        }

        private void consumeOrThrow() {
            if (!budget.tryConsume()) {
                executionStats.recordRateLimitExceeded(clock.instant());
                throw new io.github.rosinarasto.sync.core.exception.RateLimitExceededException("mocked 429");
            }
        }

        private Instant resolveAfter(Instant now, Duration lookBackWindow, Instant fetchedUntil, boolean isUpdate) {
            if (isUpdate || fetchedUntil == null) {
                return now.minus(lookBackWindow);
            }
            Instant after = fetchedUntil.minus(lookBackWindow);
            return after.isAfter(now) ? now : after;
        }

        private long athleteIdFromToken(String accessToken) {
            return Long.parseLong(accessToken.substring(accessToken.indexOf('-') + 1));
        }
    }

    private static final class FakeStravaAuthClient implements StravaAuthClient {

        private final Clock clock;

        private FakeStravaAuthClient(Clock clock) {
            this.clock = clock;
        }

        @Override
        public StravaAuthTokenResponse exchangeAuthorizationCode(String code) {
            long athleteId = Long.parseLong(code);
            return new StravaAuthTokenResponse(
                    "token-" + athleteId,
                    "refresh-" + athleteId,
                    clock.instant().plus(Duration.ofDays(365)).getEpochSecond(),
                    new StravaAthleteResponse(athleteId, "Test", "Athlete")
            );
        }

        @Override
        public StravaRefreshTokenResponse refreshToken(String refreshToken) {
            String suffix = refreshToken.substring(refreshToken.indexOf('-') + 1);
            return new StravaRefreshTokenResponse(
                    "token-" + suffix,
                    "refresh-" + suffix,
                    clock.instant().plus(Duration.ofDays(365)).getEpochSecond()
            );
        }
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

    private static final class SimulatedStravaReadBudget {

        private static final Duration SHORT_WINDOW = Duration.ofMinutes(15);

        private final Clock clock;
        private final int shortLimit;
        private final int dailyLimit;
        private Instant shortWindowStart;
        private LocalDate usageDayUtc;
        private int shortUsage;
        private int dailyUsage;

        private SimulatedStravaReadBudget(Clock clock, int shortLimit, int dailyLimit) {
            this.clock = clock;
            this.shortLimit = shortLimit;
            this.dailyLimit = dailyLimit;
            refreshWindows();
        }

        boolean tryConsume() {
            refreshWindows();
            if (shortUsage >= shortLimit || dailyUsage >= dailyLimit) {
                return false;
            }
            shortUsage++;
            dailyUsage++;
            return true;
        }

        RateLimitSnapshot snapshot() {
            refreshWindows();
            RateLimitWindow readWindow = new RateLimitWindow(shortLimit, dailyLimit, shortUsage, dailyUsage);
            return new RateLimitSnapshot(Optional.empty(), Optional.of(readWindow), clock.instant());
        }

        private void refreshWindows() {
            Instant now = clock.instant();
            if (shortWindowStart == null || now.isBefore(shortWindowStart) || !now.isBefore(shortWindowStart.plus(SHORT_WINDOW))) {
                long elapsedShortWindows = shortWindowStart == null ? 0L : Duration.between(shortWindowStart, now).toMinutes() / SHORT_WINDOW.toMinutes();
                shortWindowStart = shortWindowStart == null ? now : shortWindowStart.plus(SHORT_WINDOW.multipliedBy(Math.max(1L, elapsedShortWindows)));
                shortUsage = 0;
            }

            LocalDate currentDayUtc = now.atZone(ZoneOffset.UTC).toLocalDate();
            if (usageDayUtc == null || !usageDayUtc.equals(currentDayUtc)) {
                usageDayUtc = currentDayUtc;
                dailyUsage = 0;
            }
        }
    }

    private static final class ExecutionStats {

        private final int[] totalRequests = new int[RUNTIME_DAYS];
        private final int[] inactiveRequests = new int[RUNTIME_DAYS];
        private final int[] emptyPageDiscoveries = new int[RUNTIME_DAYS];
        private final int[] persistedOnlyDiscoveries = new int[RUNTIME_DAYS];
        private final int[] noActivityTodayChecks = new int[RUNTIME_DAYS];
        private final int[] futureActivityTodayChecks = new int[RUNTIME_DAYS];
        private final int[] rateLimitExceeded = new int[RUNTIME_DAYS];
        private final int[] incidentWindows = new int[RUNTIME_DAYS];
        private boolean incidentThisTick;

        void resetTick() {
            incidentThisTick = false;
        }

        void recordRequest(
                Instant now,
                boolean activeDataPresent,
                boolean emptyPage,
                boolean persistedOnly,
                boolean noActivityToday,
                boolean futureActivityToday
        ) {
            int dayIndex = dayIndex(now);
            totalRequests[dayIndex]++;
            if (!activeDataPresent) {
                inactiveRequests[dayIndex]++;
            }
            if (emptyPage) {
                emptyPageDiscoveries[dayIndex]++;
            }
            if (persistedOnly) {
                persistedOnlyDiscoveries[dayIndex]++;
            }
            if (noActivityToday) {
                noActivityTodayChecks[dayIndex]++;
            }
            if (futureActivityToday) {
                futureActivityTodayChecks[dayIndex]++;
            }
        }

        void recordRateLimitExceeded(Instant now) {
            int dayIndex = dayIndex(now);
            rateLimitExceeded[dayIndex]++;
            incidentThisTick = true;
        }

        void finishTick(Instant now) {
            if (incidentThisTick) {
                incidentWindows[dayIndex(now)]++;
            }
        }

        int totalRequests() {
            return sum(totalRequests);
        }

        int inactiveRequests() {
            return sum(inactiveRequests);
        }

        int emptyPageDiscoveries() {
            return sum(emptyPageDiscoveries);
        }

        int persistedOnlyDiscoveries() {
            return sum(persistedOnlyDiscoveries);
        }

        int noActivityTodayChecks() {
            return sum(noActivityTodayChecks);
        }

        int futureActivityTodayChecks() {
            return sum(futureActivityTodayChecks);
        }

        int rateLimitExceededCount() {
            return sum(rateLimitExceeded);
        }

        int rateLimitIncidentWindows() {
            return sum(incidentWindows);
        }

        int totalRequests(int dayIndex) {
            return totalRequests[dayIndex];
        }

        int inactiveRequests(int dayIndex) {
            return inactiveRequests[dayIndex];
        }

        int emptyPageDiscoveries(int dayIndex) {
            return emptyPageDiscoveries[dayIndex];
        }

        int persistedOnlyDiscoveries(int dayIndex) {
            return persistedOnlyDiscoveries[dayIndex];
        }

        int noActivityTodayChecks(int dayIndex) {
            return noActivityTodayChecks[dayIndex];
        }

        int futureActivityTodayChecks(int dayIndex) {
            return futureActivityTodayChecks[dayIndex];
        }

        int rateLimitExceededCount(int dayIndex) {
            return rateLimitExceeded[dayIndex];
        }

        int rateLimitIncidentWindows(int dayIndex) {
            return incidentWindows[dayIndex];
        }

        private int sum(int[] values) {
            int sum = 0;
            for (int value : values) {
                sum += value;
            }
            return sum;
        }

        private int dayIndex(Instant instant) {
            long dayIndex = Duration.between(SYNC_START_AT, instant).toDays();
            if (dayIndex < 0L) {
                return 0;
            }
            if (dayIndex >= RUNTIME_DAYS) {
                return RUNTIME_DAYS - 1;
            }
            return (int) dayIndex;
        }
    }

    private static final class ActivityEvent {

        private final long eventId;
        private final long athleteId;
        private final int populationDayIndex;
        private final Instant availableAt;
        private Instant syncedAt;

        private ActivityEvent(long eventId, long athleteId, int populationDayIndex, Instant availableAt) {
            this.eventId = eventId;
            this.athleteId = athleteId;
            this.populationDayIndex = populationDayIndex;
            this.availableAt = availableAt;
        }

        long eventId() {
            return eventId;
        }

        long athleteId() {
            return athleteId;
        }

        int populationDayIndex() {
            return populationDayIndex;
        }

        Instant availableAt() {
            return availableAt;
        }

        boolean isBacklogEvent() {
            return availableAt.isBefore(SYNC_START_AT);
        }

        OptionalInt runtimeDayIndex() {
            if (availableAt.isBefore(SYNC_START_AT)) {
                return OptionalInt.empty();
            }

            Instant runtimeEnd = SYNC_START_AT.plus(EXPERIMENT_DURATION);
            if (!availableAt.isBefore(runtimeEnd)) {
                return OptionalInt.empty();
            }

            return OptionalInt.of((int) Duration.between(SYNC_START_AT, availableAt).toDays());
        }

        Instant syncedAt() {
            return syncedAt;
        }

        boolean isSynced() {
            return syncedAt != null;
        }

        void markSynced(Instant syncedAt) {
            this.syncedAt = syncedAt;
        }
    }

    private static final class FakeStravaDataSink implements StravaDataSink {

        private final AthletePopulation population;
        private final Clock clock;
        private final Map<Long, Set<Long>> persistedIdsByAthleteId = new LinkedHashMap<>();

        private FakeStravaDataSink(AthletePopulation population, Clock clock, StartCondition startCondition) {
            this.population = population;
            this.clock = clock;
            if (startCondition == StartCondition.STEADY_STATE) {
                preloadPersistedHistory();
            }
        }

        @Override
        public Set<Long> findExistingActivityIds(Long athleteId, Collection<Long> stravaActivityIds) {
            Set<Long> persisted = persistedIdsByAthleteId.getOrDefault(athleteId, Set.of());
            return stravaActivityIds.stream()
                    .filter(persisted::contains)
                    .collect(Collectors.toSet());
        }

        @Override
        public void persistActivity(Long athleteId, io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto activity, boolean isUpdate) {
            population.eventById(activity.stravaId())
                    .ifPresent(event -> event.markSynced(clock.instant()));
            persistedIdsByAthleteId.computeIfAbsent(athleteId, ignored -> new LinkedHashSet<>()).add(activity.stravaId());
        }

        @Override
        public void persistWeight(io.github.rosinarasto.sync.adapter.strava.model.dto.StravaAthleteWeightDto weight) {
        }

        boolean isPersisted(Long athleteId, Long activityId) {
            return persistedIdsByAthleteId.getOrDefault(athleteId, Set.of()).contains(activityId);
        }

        private void preloadPersistedHistory() {
            for (Map.Entry<Long, List<ActivityEvent>> entry : population.eventsByAthleteId().entrySet()) {
                Long athleteId = entry.getKey();
                Set<Long> persistedIds = persistedIdsByAthleteId.computeIfAbsent(athleteId, ignored -> new LinkedHashSet<>());
                for (ActivityEvent event : entry.getValue()) {
                    if (!event.isBacklogEvent()) {
                        continue;
                    }
                    event.markSynced(event.availableAt());
                    persistedIds.add(event.eventId());
                }
            }
        }
    }

    private static final class InMemoryStravaTokenRepository implements StravaTokenRepository {

        private final Map<Long, StravaTokenEntity> tokens = new LinkedHashMap<>();

        private InMemoryStravaTokenRepository(List<StravaTokenEntity> initialTokens) {
            for (StravaTokenEntity token : initialTokens) {
                tokens.put(token.getAthleteId(), token);
            }
        }

        @Override
        public List<StravaTokenEntity> findAll() {
            return new ArrayList<>(tokens.values());
        }

        @Override
        public List<StravaTokenEntity> findAllById(Iterable<Long> ids) {
            List<StravaTokenEntity> found = new ArrayList<>();
            for (Long id : ids) {
                StravaTokenEntity token = tokens.get(id);
                if (token != null) {
                    found.add(token);
                }
            }
            return found;
        }

        @Override
        public <S extends StravaTokenEntity> S save(S entity) {
            tokens.put(entity.getAthleteId(), entity);
            return entity;
        }

        @Override
        public <S extends StravaTokenEntity> List<S> saveAll(Iterable<S> entities) {
            List<S> saved = new ArrayList<>();
            for (S entity : entities) {
                save(entity);
                saved.add(entity);
            }
            return saved;
        }

        @Override
        public Optional<StravaTokenEntity> findById(Long aLong) {
            return Optional.ofNullable(tokens.get(aLong));
        }

        @Override
        public boolean existsById(Long aLong) {
            return tokens.containsKey(aLong);
        }

        @Override
        public long count() {
            return tokens.size();
        }

        @Override
        public void deleteById(Long aLong) {
            tokens.remove(aLong);
        }

        @Override
        public void delete(StravaTokenEntity entity) {
            tokens.remove(entity.getAthleteId());
        }

        @Override
        public void deleteAllById(Iterable<? extends Long> longs) {
            for (Long id : longs) {
                tokens.remove(id);
            }
        }

        @Override
        public void deleteAll(Iterable<? extends StravaTokenEntity> entities) {
            for (StravaTokenEntity entity : entities) {
                delete(entity);
            }
        }

        @Override
        public void deleteAll() {
            tokens.clear();
        }

        @Override
        public void flush() {
        }

        @Override
        public <S extends StravaTokenEntity> S saveAndFlush(S entity) {
            return save(entity);
        }

        @Override
        public <S extends StravaTokenEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
            return saveAll(entities);
        }

        @Override
        public void deleteAllInBatch(Iterable<StravaTokenEntity> entities) {
            deleteAll(entities);
        }

        @Override
        public void deleteAllByIdInBatch(Iterable<Long> longs) {
            deleteAllById(longs);
        }

        @Override
        public void deleteAllInBatch() {
            deleteAll();
        }

        @Override
        public StravaTokenEntity getOne(Long aLong) {
            return tokens.get(aLong);
        }

        @Override
        public StravaTokenEntity getById(Long aLong) {
            return tokens.get(aLong);
        }

        @Override
        public StravaTokenEntity getReferenceById(Long aLong) {
            return tokens.get(aLong);
        }

        @Override
        public Page<StravaTokenEntity> findAll(Pageable pageable) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<StravaTokenEntity> findAll(Sort sort) {
            return findAll();
        }

        @Override
        public <S extends StravaTokenEntity> Optional<S> findOne(Example<S> example) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends StravaTokenEntity> List<S> findAll(Example<S> example) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends StravaTokenEntity> List<S> findAll(Example<S> example, Sort sort) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends StravaTokenEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends StravaTokenEntity> long count(Example<S> example) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends StravaTokenEntity> boolean exists(Example<S> example) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends StravaTokenEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
            throw new UnsupportedOperationException();
        }
    }

    private static final class InMemoryStravaActivitiesCursorRepository implements StravaActivitiesCursorRepository {

        private final Map<Long, StravaActivitiesCursorEntity> cursors = new LinkedHashMap<>();

        @Override
        public Optional<StravaActivitiesCursorEntity> findWithPendingIdsByAthleteId(Long athleteId) {
            return Optional.ofNullable(cursors.get(athleteId));
        }

        @Override
        public void deleteAllByAthleteIdIn(Collection<Long> athleteId) {
            athleteId.forEach(cursors::remove);
        }

        @Override
        public List<StravaActivitiesCursorEntity> findAll() {
            return new ArrayList<>(cursors.values());
        }

        @Override
        public List<StravaActivitiesCursorEntity> findAllById(Iterable<Long> ids) {
            List<StravaActivitiesCursorEntity> found = new ArrayList<>();
            for (Long id : ids) {
                StravaActivitiesCursorEntity cursor = cursors.get(id);
                if (cursor != null) {
                    found.add(cursor);
                }
            }
            return found;
        }

        @Override
        public <S extends StravaActivitiesCursorEntity> S save(S entity) {
            cursors.put(entity.getAthleteId(), entity);
            return entity;
        }

        @Override
        public <S extends StravaActivitiesCursorEntity> List<S> saveAll(Iterable<S> entities) {
            List<S> saved = new ArrayList<>();
            for (S entity : entities) {
                save(entity);
                saved.add(entity);
            }
            return saved;
        }

        @Override
        public Optional<StravaActivitiesCursorEntity> findById(Long aLong) {
            return Optional.ofNullable(cursors.get(aLong));
        }

        @Override
        public boolean existsById(Long aLong) {
            return cursors.containsKey(aLong);
        }

        @Override
        public long count() {
            return cursors.size();
        }

        @Override
        public void deleteById(Long aLong) {
            cursors.remove(aLong);
        }

        @Override
        public void delete(StravaActivitiesCursorEntity entity) {
            cursors.remove(entity.getAthleteId());
        }

        @Override
        public void deleteAllById(Iterable<? extends Long> longs) {
            for (Long id : longs) {
                cursors.remove(id);
            }
        }

        @Override
        public void deleteAll(Iterable<? extends StravaActivitiesCursorEntity> entities) {
            for (StravaActivitiesCursorEntity entity : entities) {
                delete(entity);
            }
        }

        @Override
        public void deleteAll() {
            cursors.clear();
        }

        @Override
        public void flush() {
        }

        @Override
        public <S extends StravaActivitiesCursorEntity> S saveAndFlush(S entity) {
            return save(entity);
        }

        @Override
        public <S extends StravaActivitiesCursorEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
            return saveAll(entities);
        }

        @Override
        public void deleteAllInBatch(Iterable<StravaActivitiesCursorEntity> entities) {
            deleteAll(entities);
        }

        @Override
        public void deleteAllByIdInBatch(Iterable<Long> longs) {
            deleteAllById(longs);
        }

        @Override
        public void deleteAllInBatch() {
            deleteAll();
        }

        @Override
        public StravaActivitiesCursorEntity getOne(Long aLong) {
            return cursors.get(aLong);
        }

        @Override
        public StravaActivitiesCursorEntity getById(Long aLong) {
            return cursors.get(aLong);
        }

        @Override
        public StravaActivitiesCursorEntity getReferenceById(Long aLong) {
            return cursors.get(aLong);
        }

        @Override
        public Page<StravaActivitiesCursorEntity> findAll(Pageable pageable) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<StravaActivitiesCursorEntity> findAll(Sort sort) {
            return findAll();
        }

        @Override
        public <S extends StravaActivitiesCursorEntity> Optional<S> findOne(Example<S> example) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends StravaActivitiesCursorEntity> List<S> findAll(Example<S> example) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends StravaActivitiesCursorEntity> List<S> findAll(Example<S> example, Sort sort) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends StravaActivitiesCursorEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends StravaActivitiesCursorEntity> long count(Example<S> example) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends StravaActivitiesCursorEntity> boolean exists(Example<S> example) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <S extends StravaActivitiesCursorEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
            throw new UnsupportedOperationException();
        }
    }

    private static final class InMemoryActivitiesRepository implements ActivitiesSyncTaskStatusRepository {

        private final Map<Long, ActivitiesSyncTaskStatusEntity> statuses = new LinkedHashMap<>();
        private final Map<Long, List<ActivityEvent>> eventsByAthleteId = new LinkedHashMap<>();
        private final Clock clock;

        private InMemoryActivitiesRepository(List<ActivitiesSyncTaskStatusEntity> initialStatuses, AthletePopulation population, Clock clock) {
            this.clock = clock;
            for (ActivitiesSyncTaskStatusEntity status : initialStatuses) {
                statuses.put(status.getAthleteId(), status);
                eventsByAthleteId.put(status.getAthleteId(), new ArrayList<>(population.eventsOf(status.getAthleteId())));
            }
        }

        int backlogEventsTotal() {
            return (int) allEvents()
                    .filter(ActivityEvent::isBacklogEvent)
                    .count();
        }

        int backlogEventsSynced() {
            return (int) allEvents()
                    .filter(ActivityEvent::isBacklogEvent)
                    .filter(ActivityEvent::isSynced)
                    .count();
        }

        int activityEventsTotal(int dayIndex) {
            return (int) allEvents()
                    .filter(event -> event.runtimeDayIndex().isPresent())
                    .filter(event -> event.runtimeDayIndex().getAsInt() == dayIndex)
                    .count();
        }

        int activityEventsSynced(int dayIndex) {
            return (int) allEvents()
                    .filter(event -> event.runtimeDayIndex().isPresent())
                    .filter(event -> event.runtimeDayIndex().getAsInt() == dayIndex)
                    .filter(ActivityEvent::isSynced)
                    .count();
        }

        double averageActivitySyncDelayMinutesUpTo(int maxDayIndexInclusive) {
            return allEvents()
                    .filter(event -> event.runtimeDayIndex().isPresent())
                    .filter(event -> event.runtimeDayIndex().getAsInt() <= maxDayIndexInclusive)
                    .filter(ActivityEvent::isSynced)
                    .mapToLong(event -> Duration.between(event.availableAt(), event.syncedAt()).toMinutes())
                    .average()
                    .orElse(0.0);
        }

        double averageActivitySyncDelayMinutes(int dayIndex) {
            return allEvents()
                    .filter(event -> event.runtimeDayIndex().isPresent())
                    .filter(event -> event.runtimeDayIndex().getAsInt() == dayIndex)
                    .filter(ActivityEvent::isSynced)
                    .mapToLong(event -> Duration.between(event.availableAt(), event.syncedAt()).toMinutes())
                    .average()
                    .orElse(0.0);
        }

        double syncedWithin24hPercentUpTo(int maxDayIndexInclusive) {
            int totalEvents = activityEventsTotalUpTo(maxDayIndexInclusive);
            if (totalEvents == 0) {
                return 0.0;
            }
            long syncedWithin = allEvents()
                    .filter(event -> event.runtimeDayIndex().isPresent())
                    .filter(event -> event.runtimeDayIndex().getAsInt() <= maxDayIndexInclusive)
                    .filter(ActivityEvent::isSynced)
                    .filter(event -> Duration.between(event.availableAt(), event.syncedAt()).compareTo(ACTIVITY_FRESHNESS_SLA) <= 0)
                    .count();
            return syncedWithin * 100.0 / totalEvents;
        }

        double syncedWithin24hPercent(int dayIndex) {
            int totalEvents = activityEventsTotal(dayIndex);
            if (totalEvents == 0) {
                return 0.0;
            }
            long syncedWithin = allEvents()
                    .filter(event -> event.runtimeDayIndex().isPresent())
                    .filter(event -> event.runtimeDayIndex().getAsInt() == dayIndex)
                    .filter(ActivityEvent::isSynced)
                    .filter(event -> Duration.between(event.availableAt(), event.syncedAt()).compareTo(ACTIVITY_FRESHNESS_SLA) <= 0)
                    .count();
            return syncedWithin * 100.0 / totalEvents;
        }

        private int activityEventsTotalUpTo(int maxDayIndexInclusive) {
            return (int) allEvents()
                    .filter(event -> event.runtimeDayIndex().isPresent())
                    .filter(event -> event.runtimeDayIndex().getAsInt() <= maxDayIndexInclusive)
                    .count();
        }

        private java.util.stream.Stream<ActivityEvent> allEvents() {
            return eventsByAthleteId.values().stream().flatMap(List::stream);
        }

        @Override
        public List<ActivitiesSyncTaskStatusEntity> findAllNonBlocked() {
            return statuses.values().stream()
                    .filter(status -> status.getTaskState() == TaskState.ACTIVE)
                    .filter(status -> status.getBlockedUntil() == null || !status.getBlockedUntil().isAfter(clock.instant()))
                    .toList();
        }

        @Override
        public Optional<ActivitiesSyncTaskStatusEntity> findByAthleteId(Long athleteId) {
            ActivitiesSyncTaskStatusEntity status = statuses.get(athleteId);
            if (status == null) {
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
            ActivitiesSyncTaskStatusEntity status = statuses.get(syncTaskStatusId.getAthleteId());
            if (status == null || syncTaskStatusId.getTaskType() != SyncTaskType.ACTIVITIES) {
                return Optional.empty();
            }
            return Optional.of(status);
        }

        @Override
        public boolean existsById(SyncTaskStatusId syncTaskStatusId) {
            return statuses.containsKey(syncTaskStatusId.getAthleteId());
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
        public Optional<WeightSyncTaskStatusEntity> findByAthleteId(Long athleteId) {
            return Optional.empty();
        }

        @Override
        public <S extends WeightSyncTaskStatusEntity> S save(S entity) {
            return entity;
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
            return entity;
        }

        @Override
        public <S extends WeightSyncTaskStatusEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
            return List.of();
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
            return List.of();
        }

        @Override
        public Optional<WeightSyncTaskStatusEntity> findById(SyncTaskStatusId syncTaskStatusId) {
            return Optional.empty();
        }

        @Override
        public boolean existsById(SyncTaskStatusId syncTaskStatusId) {
            return false;
        }

        @Override
        public long count() {
            return 0L;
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
