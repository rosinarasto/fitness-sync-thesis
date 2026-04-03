package io.github.rosinarasto.sync.core;

import io.github.rosinarasto.sync.core.api.*;
import io.github.rosinarasto.sync.core.config.TimeConfiguration;
import io.github.rosinarasto.sync.core.config.SyncScoringProperties;
import io.github.rosinarasto.sync.core.config.settings.AutoTunedSyncScoringSettingsResolver;
import io.github.rosinarasto.sync.core.config.settings.FixedSyncScoringSettingsResolver;
import io.github.rosinarasto.sync.core.config.settings.RateLimitSettings;
import io.github.rosinarasto.sync.core.config.settings.SyncCoreSettingsConfiguration;
import io.github.rosinarasto.sync.core.config.settings.SyncScoringSettings;
import io.github.rosinarasto.sync.core.config.settings.SyncScoringSettingsResolver;
import io.github.rosinarasto.sync.core.engine.SyncEngineImpl;
import io.github.rosinarasto.sync.core.execution.SyncExecutor;
import io.github.rosinarasto.sync.core.execution.statushandler.ActivitiesSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.execution.statushandler.SyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.execution.statushandler.WeightSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.jpa.repository.WeightSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.orchestration.SyncOrchestrator;
import io.github.rosinarasto.sync.core.orchestration.ratelimit.RateLimitServiceImpl;
import io.github.rosinarasto.sync.core.orchestration.registry.SyncTaskRegistry;
import io.github.rosinarasto.sync.core.orchestration.registry.SyncTaskStatusHandlerRegistry;
import io.github.rosinarasto.sync.core.policy.BackoffPolicy;
import io.github.rosinarasto.sync.core.policy.RetryPolicy;
import io.github.rosinarasto.sync.core.service.SyncScoringService;
import io.github.rosinarasto.sync.core.service.SyncTaskStatusService;
import io.github.rosinarasto.sync.core.service.impl.ActivitiesSyncTaskServiceImpl;
import io.github.rosinarasto.sync.core.service.impl.WeightSyncTaskServiceImpl;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import java.time.Clock;
import java.util.List;

/**
 * Explicit bean registration for {@code sync-core}.
 * <p>
 * This exists to keep {@code SyncCoreAutoConfig} free of broad package scanning.
 */
@Configuration
@Import({
        TimeConfiguration.class,
        SyncCoreSettingsConfiguration.class
})
public class SyncCoreBeansConfiguration {

    @Bean
    @ConditionalOnMissingBean(ActivitiesSyncTaskService.class)
    public ActivitiesSyncTaskService activitiesSyncTaskService(
            ActivitiesSyncTaskStatusRepository repo
    ) {
        return new ActivitiesSyncTaskServiceImpl(repo);
    }

    @Bean
    @ConditionalOnMissingBean(WeightSyncTaskService.class)
    public WeightSyncTaskService weightSyncTaskService(
            WeightSyncTaskStatusRepository repo
    ) {
        return new WeightSyncTaskServiceImpl(repo);
    }

    @Bean
    @ConditionalOnMissingBean
    public BackoffPolicy backoffPolicy() {
        return new BackoffPolicy();
    }

    @Bean
    @ConditionalOnMissingBean
    public RetryPolicy retryPolicy() {
        return new RetryPolicy();
    }

    @Bean
    @ConditionalOnMissingBean
    public SyncTaskRegistry syncTaskRegistry(List<SyncTask> taskList) {
        return new SyncTaskRegistry(taskList);
    }

    @Bean
    @ConditionalOnMissingBean(RateLimitService.class)
    public RateLimitService rateLimitService(Clock clock, RateLimitSettings settings) {
        return new RateLimitServiceImpl(clock, settings);
    }

    @Bean
    @ConditionalOnMissingBean
    public SyncScoringService syncScoringService(Clock clock) {
        return new SyncScoringService(clock);
    }

    @Bean
    @ConditionalOnMissingBean
    public SyncTaskStatusService syncTaskStatusService(
            ActivitiesSyncTaskStatusRepository activitiesRepo,
            WeightSyncTaskStatusRepository weightRepo
    ) {
        return new SyncTaskStatusService(activitiesRepo, weightRepo);
    }

    @Bean
    @ConditionalOnMissingBean
    public SyncScoringSettingsResolver syncScoringSettingsResolver(
            SyncScoringProperties props,
            SyncScoringSettings settings,
            Clock clock,
            SyncTaskStatusService statusService
    ) {
        if (Boolean.TRUE.equals(props.autoTuneEnabled())) {
            return new AutoTunedSyncScoringSettingsResolver(
                    statusService::countAllNonBlockedTasks,
                    settings,
                    clock,
                    props.autoTuneRefreshInterval()
            );
        }

        return new FixedSyncScoringSettingsResolver(settings);
    }

    @Bean
    @ConditionalOnMissingBean
    public SyncOrchestrator syncOrchestrator(
            SyncScoringService scoringService,
            SyncScoringSettingsResolver syncScoringSettingsResolver,
            SyncTaskStatusService statusService,
            RateLimitService rateLimitService,
            SyncTaskRegistry taskRegistry,
            SyncTaskStatusHandlerRegistry statusHandlerRegistry
    ) {
        return new SyncOrchestrator(
                scoringService,
                syncScoringSettingsResolver,
                statusService,
                rateLimitService,
                taskRegistry,
                statusHandlerRegistry
        );
    }

    @Bean
    @ConditionalOnMissingBean
    public ActivitiesSyncTaskStatusHandler activitiesSyncTaskStatusHandler(
            ActivitiesSyncTaskStatusRepository repo
    ) {
        return new ActivitiesSyncTaskStatusHandler(repo);
    }

    @Bean
    @ConditionalOnMissingBean
    public WeightSyncTaskStatusHandler weightSyncTaskStatusHandler(
            WeightSyncTaskStatusRepository repo
    ) {
        return new WeightSyncTaskStatusHandler(repo);
    }

    @Bean
    @ConditionalOnMissingBean
    public SyncTaskStatusHandlerRegistry syncTaskStatusHandlerRegistry(List<SyncTaskStatusHandler> handlers) {
        return new SyncTaskStatusHandlerRegistry(handlers);
    }

    @Bean
    @ConditionalOnMissingBean
    public SyncExecutor syncExecutor(
            Clock clock,
            BackoffPolicy backoffPolicy,
            RetryPolicy retryPolicy
    ) {
        return new SyncExecutor(clock, backoffPolicy, retryPolicy);
    }

    @Bean
    @ConditionalOnMissingBean(SyncEngine.class)
    public SyncEngine syncEngine(SyncExecutor executor, SyncOrchestrator orchestrator) {
        return new SyncEngineImpl(executor, orchestrator);
    }
}
