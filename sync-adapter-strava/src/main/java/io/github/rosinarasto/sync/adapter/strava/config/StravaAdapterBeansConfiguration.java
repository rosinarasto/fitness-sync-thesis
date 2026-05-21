package io.github.rosinarasto.sync.adapter.strava.config;

import io.github.rosinarasto.sync.adapter.strava.api.ActivitiesSyncRequestService;
import io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink;
import io.github.rosinarasto.sync.adapter.strava.api.StravaOAuthService;
import io.github.rosinarasto.sync.adapter.strava.api.WeightSyncRequestService;
import io.github.rosinarasto.sync.adapter.strava.client.StravaApiClient;
import io.github.rosinarasto.sync.adapter.strava.client.StravaAuthClient;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesCursorService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaAthleteService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaTokenLookupService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaTokenRefreshService;
import io.github.rosinarasto.sync.adapter.strava.service.SyncInitService;
import io.github.rosinarasto.sync.adapter.strava.service.TokenManagementService;
import io.github.rosinarasto.sync.adapter.strava.service.impl.ActivitiesSyncRequestServiceImpl;
import io.github.rosinarasto.sync.adapter.strava.service.impl.StravaOAuthServiceImpl;
import io.github.rosinarasto.sync.adapter.strava.service.impl.WeightSyncRequestServiceImpl;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.StravaActivityMapper;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.StravaAthleteMapper;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.StravaWeightMapper;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaRequestValidator;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaTokenValidator;
import io.github.rosinarasto.sync.adapter.strava.synctask.activities.ActivitiesFetchDetailsStep;
import io.github.rosinarasto.sync.adapter.strava.synctask.activities.ActivitiesListIdsStep;
import io.github.rosinarasto.sync.adapter.strava.synctask.activities.ActivitiesSyncLifecycle;
import io.github.rosinarasto.sync.adapter.strava.synctask.activities.ActivitiesSyncRunner;
import io.github.rosinarasto.sync.adapter.strava.synctask.activities.ActivitiesSyncTask;
import io.github.rosinarasto.sync.adapter.strava.synctask.WeightSyncTask;
import io.github.rosinarasto.sync.core.api.ActivitiesSyncTaskService;
import io.github.rosinarasto.sync.core.api.WeightSyncTaskService;
import io.github.rosinarasto.sync.core.config.settings.ActivitiesSyncSettings;
import io.github.rosinarasto.sync.core.execution.statushandler.ActivitiesSyncTaskStatusHandler;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Strava adapter higher-level services, public API and sync task beans.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnEnabledStravaAdapter
public class StravaAdapterBeansConfiguration {

    // -------------------------------------------------------------------------
    // Internal services
    // -------------------------------------------------------------------------

    @Bean
    @ConditionalOnMissingBean
    public ActivitiesSyncLifecycle activitiesSyncLifecycle(
            ActivitiesSyncTaskStatusHandler activitiesSyncTaskStatusHandler,
            StravaActivitiesCursorService cursorService
    ) {
        return new ActivitiesSyncLifecycle(activitiesSyncTaskStatusHandler, cursorService);
    }

    @Bean
    @ConditionalOnMissingBean
    public ActivitiesListIdsStep activitiesListIdsStep(
            StravaActivitiesService stravaActivitiesService,
            StravaDataSink stravaDataSink,
            ActivitiesSyncLifecycle activitiesSyncLifecycle,
            Clock clock
    ) {
        return new ActivitiesListIdsStep(stravaActivitiesService, stravaDataSink, activitiesSyncLifecycle, clock);
    }

    @Bean
    @ConditionalOnMissingBean
    public ActivitiesFetchDetailsStep activitiesFetchDetailsStep(
            StravaActivitiesService stravaActivitiesService,
            StravaDataSink stravaDataSink,
            ActivitiesSyncLifecycle activitiesSyncLifecycle
    ) {
        return new ActivitiesFetchDetailsStep(stravaActivitiesService, stravaDataSink, activitiesSyncLifecycle);
    }

    @Bean
    @ConditionalOnMissingBean
    public ActivitiesSyncRunner activitiesSyncRunner(
            ActivitiesListIdsStep activitiesListIdsStep,
            ActivitiesFetchDetailsStep activitiesFetchDetailsStep
    ) {
        return new ActivitiesSyncRunner(activitiesListIdsStep, activitiesFetchDetailsStep);
    }

    @Bean
    @ConditionalOnMissingBean
    public StravaTokenRefreshService stravaTokenRefreshService(
            StravaAuthClient stravaAuthClient,
            StravaTokenValidator stravaTokenValidator
    ) {
        return new StravaTokenRefreshService(stravaAuthClient, stravaTokenValidator);
    }

    @Bean
    @ConditionalOnMissingBean
    public TokenManagementService tokenManagementService(
            StravaTokenRepository tokenRepository,
            StravaTokenRefreshService refreshService,
            Clock clock
    ) {
        return new TokenManagementService(tokenRepository, refreshService, clock);
    }

    @Bean
    @ConditionalOnMissingBean
    public StravaActivitiesService stravaActivitiesService(
            StravaApiClient apiClient,
            StravaActivityMapper activityMapper,
            StravaTokenValidator stravaTokenValidator,
            StravaRequestValidator stravaRequestValidator
    ) {
        return new StravaActivitiesService(apiClient, activityMapper, stravaTokenValidator, stravaRequestValidator);
    }

    @Bean
    @ConditionalOnMissingBean
    public StravaAthleteService stravaAthleteService(
            StravaApiClient apiClient,
            StravaWeightMapper weightMapper,
            Clock clock
    ) {
        return new StravaAthleteService(apiClient, weightMapper, clock);
    }

    @Bean
    @ConditionalOnMissingBean
    public StravaTokenLookupService stravaTokenLookupService(
            StravaTokenRepository tokenRepository,
            StravaTokenValidator tokenValidator
    ) {
        return new StravaTokenLookupService(tokenRepository, tokenValidator);
    }

    @Bean
    @ConditionalOnMissingBean
    public SyncInitService syncInitService(ActivitiesSyncTaskService activitiesSyncTaskService, WeightSyncTaskService weightSyncTaskService) {
        return new SyncInitService(activitiesSyncTaskService, weightSyncTaskService);
    }

    // -------------------------------------------------------------------------
    // Public adapter API services
    // -------------------------------------------------------------------------

    @Bean
    @ConditionalOnMissingBean(StravaOAuthService.class)
    public StravaOAuthService stravaOAuthService(
            StravaAuthClient authClient,
            StravaAthleteMapper athleteMapper,
            StravaTokenRepository tokenRepository,
            StravaTokenValidator tokenValidator
    ) {
        return new StravaOAuthServiceImpl(authClient, athleteMapper, tokenRepository, tokenValidator);
    }

    @Bean
    @ConditionalOnMissingBean(ActivitiesSyncRequestService.class)
    public ActivitiesSyncRequestService activitiesSyncRequestService(
            ActivitiesSyncTaskService activitiesSyncTaskService,
            StravaActivitiesCursorService cursorService,
            StravaTokenLookupService lookupService,
            StravaRequestValidator requestValidator
    ) {
        return new ActivitiesSyncRequestServiceImpl(activitiesSyncTaskService, cursorService, lookupService, requestValidator);
    }

    @Bean
    @ConditionalOnMissingBean(WeightSyncRequestService.class)
    public WeightSyncRequestService weightSyncRequestService(
            WeightSyncTaskService weightSyncTaskService,
            StravaTokenLookupService lookupService
    ) {
        return new WeightSyncRequestServiceImpl(weightSyncTaskService, lookupService);
    }

    // -------------------------------------------------------------------------
    // Sync tasks (discovered by sync-core's SyncTaskRegistry via List<SyncTask>)
    // -------------------------------------------------------------------------

    @Bean
    @ConditionalOnMissingBean
    public ActivitiesSyncTask activitiesSyncTask(
            TokenManagementService tokenManagementService,
            ActivitiesSyncSettings settings,
            ActivitiesSyncTaskStatusHandler statusHandler,
            StravaTokenRepository tokenRepository,
            StravaActivitiesCursorService cursorService,
            ActivitiesSyncRunner runner
    ) {
        return new ActivitiesSyncTask(
                tokenManagementService,
                settings,
                statusHandler,
                tokenRepository,
                cursorService,
                runner
        );
    }

    @Bean
    @ConditionalOnMissingBean
    public WeightSyncTask weightSyncTask(
            TokenManagementService tokenManagementService,
            StravaAthleteService athleteService,
            StravaDataSink dataSink,
            StravaTokenRepository tokenRepository
    ) {
        return new WeightSyncTask(tokenManagementService, athleteService, dataSink, tokenRepository);
    }
}
