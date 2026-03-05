package io.github.rosinarasto.sync.core;

import io.github.rosinarasto.sync.core.api.RateLimitService;
import io.github.rosinarasto.sync.core.api.ActivitiesSyncTaskService;
import io.github.rosinarasto.sync.core.api.SyncEngine;
import io.github.rosinarasto.sync.core.api.SyncTask;
import io.github.rosinarasto.sync.core.api.WeightSyncTaskService;
import io.github.rosinarasto.sync.core.config.TimeConfiguration;
import io.github.rosinarasto.sync.core.config.settings.ActivitiesSyncSettings;
import io.github.rosinarasto.sync.core.config.settings.RateLimitSettings;
import io.github.rosinarasto.sync.core.config.settings.SyncCoreSettingsConfiguration;
import io.github.rosinarasto.sync.core.config.settings.SyncScoringSettings;
import io.github.rosinarasto.sync.core.execution.SyncExecutor;
import io.github.rosinarasto.sync.core.execution.registry.SyncTaskRegistry;
import io.github.rosinarasto.sync.core.execution.statushandler.ActivitiesSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.execution.statushandler.SyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.execution.statushandler.WeightSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.execution.statushandler.registry.SyncTaskStatusHandlerRegistry;
import io.github.rosinarasto.sync.core.engine.SyncEngineImpl;
import io.github.rosinarasto.sync.core.orchestration.SyncOrchestrator;
import io.github.rosinarasto.sync.core.orchestration.ratelimit.RateLimitServiceImpl;
import io.github.rosinarasto.sync.core.orchestration.taskcomplexity.ActivitiesTaskComplexity;
import io.github.rosinarasto.sync.core.orchestration.taskcomplexity.TaskComplexity;
import io.github.rosinarasto.sync.core.orchestration.taskcomplexity.TaskComplexityCalculator;
import io.github.rosinarasto.sync.core.orchestration.taskcomplexity.registry.TaskComplexityRegistry;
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
            io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository repo
    ) {
        return new ActivitiesSyncTaskServiceImpl(repo);
    }

    @Bean
    @ConditionalOnMissingBean(WeightSyncTaskService.class)
    public WeightSyncTaskService weightSyncTaskService(
            io.github.rosinarasto.sync.core.jpa.repository.WeightSyncTaskStatusRepository repo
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
    @ConditionalOnMissingBean
    public ActivitiesTaskComplexity activitiesTaskComplexity(
            Clock clock,
            ActivitiesSyncSettings settings,
            io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository activitiesRepo
    ) {
        return new ActivitiesTaskComplexity(clock, settings, activitiesRepo);
    }

    @Bean
    @ConditionalOnMissingBean
    public TaskComplexityRegistry taskComplexityRegistry(List<TaskComplexity> taskList) {
        return new TaskComplexityRegistry(taskList);
    }

    @Bean
    @ConditionalOnMissingBean
    public TaskComplexityCalculator taskComplexityCalculator(TaskComplexityRegistry registry) {
        return new TaskComplexityCalculator(registry);
    }

    @Bean
    @ConditionalOnMissingBean(RateLimitService.class)
    public RateLimitService rateLimitService(Clock clock, RateLimitSettings settings) {
        return new RateLimitServiceImpl(clock, settings);
    }

    @Bean
    @ConditionalOnMissingBean
    public SyncScoringService syncScoringService(
            Clock clock,
            TaskComplexityCalculator calculator,
            SyncScoringSettings settings
    ) {
        return new SyncScoringService(clock, calculator, settings);
    }

    @Bean
    @ConditionalOnMissingBean
    public SyncTaskStatusService syncTaskStatusService(
            io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository activitiesRepo,
            io.github.rosinarasto.sync.core.jpa.repository.WeightSyncTaskStatusRepository weightRepo
    ) {
        return new SyncTaskStatusService(activitiesRepo, weightRepo);
    }

    @Bean
    @ConditionalOnMissingBean
    public SyncOrchestrator syncOrchestrator(
            SyncScoringService scoringService,
            SyncTaskStatusService statusService,
            RateLimitService rateLimitService
    ) {
        return new SyncOrchestrator(scoringService, statusService, rateLimitService);
    }

    @Bean
    @ConditionalOnMissingBean
    public ActivitiesSyncTaskStatusHandler activitiesSyncTaskStatusHandler(
            io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository repo
    ) {
        return new ActivitiesSyncTaskStatusHandler(repo);
    }

    @Bean
    @ConditionalOnMissingBean
    public WeightSyncTaskStatusHandler weightSyncTaskStatusHandler(
            io.github.rosinarasto.sync.core.jpa.repository.WeightSyncTaskStatusRepository repo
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
            RetryPolicy retryPolicy,
            SyncTaskRegistry taskRegistry,
            SyncTaskStatusHandlerRegistry statusHandlerRegistry
    ) {
        return new SyncExecutor(clock, backoffPolicy, retryPolicy, taskRegistry, statusHandlerRegistry);
    }

    @Bean
    @ConditionalOnMissingBean(SyncEngine.class)
    public SyncEngine syncEngine(SyncExecutor executor, SyncOrchestrator orchestrator) {
        return new SyncEngineImpl(executor, orchestrator);
    }
}
