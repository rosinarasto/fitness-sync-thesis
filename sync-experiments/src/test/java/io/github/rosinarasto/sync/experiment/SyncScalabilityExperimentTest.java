package io.github.rosinarasto.sync.experiment;

import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaActivitiesResponse;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesCursorService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaTokenRefreshService;
import io.github.rosinarasto.sync.adapter.strava.service.TokenManagementService;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.StravaActivityMapper;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaRequestValidator;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaTokenValidator;
import io.github.rosinarasto.sync.adapter.strava.synctask.activities.*;
import io.github.rosinarasto.sync.core.api.RateLimitService;
import io.github.rosinarasto.sync.core.config.settings.ActivitiesSyncSettings;
import io.github.rosinarasto.sync.core.config.settings.RateLimitSettings;
import io.github.rosinarasto.sync.core.config.settings.SyncScoringSettings;
import io.github.rosinarasto.sync.core.execution.SyncExecutor;
import io.github.rosinarasto.sync.core.execution.statushandler.ActivitiesSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.execution.statushandler.WeightSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.model.ExecutableSyncCandidate;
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

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.*;

import static io.github.rosinarasto.sync.experiment.ExperimentConfig.*;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SyncScalabilityExperimentTest {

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
}
