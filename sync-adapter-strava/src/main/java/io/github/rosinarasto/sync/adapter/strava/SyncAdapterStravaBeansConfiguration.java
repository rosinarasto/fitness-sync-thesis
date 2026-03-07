package io.github.rosinarasto.sync.adapter.strava;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.github.rosinarasto.sync.adapter.strava.api.ActivitiesSyncRequestService;
import io.github.rosinarasto.sync.adapter.strava.api.StravaOAuthService;
import io.github.rosinarasto.sync.adapter.strava.api.WeightSyncRequestService;
import io.github.rosinarasto.sync.adapter.strava.client.StravaApiClient;
import io.github.rosinarasto.sync.adapter.strava.client.StravaAuthClient;
import io.github.rosinarasto.sync.adapter.strava.client.request.StravaRequestFactory;
import io.github.rosinarasto.sync.adapter.strava.config.StravaPagingProperties;
import io.github.rosinarasto.sync.adapter.strava.service.HttpService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaAthleteService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaTokenLookupService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaTokenRefreshService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesCursorService;
import io.github.rosinarasto.sync.adapter.strava.service.SyncInitService;
import io.github.rosinarasto.sync.adapter.strava.service.TokenManagementService;
import io.github.rosinarasto.sync.adapter.strava.service.impl.ActivitiesSyncRequestServiceImpl;
import io.github.rosinarasto.sync.adapter.strava.service.impl.StravaOAuthServiceImpl;
import io.github.rosinarasto.sync.adapter.strava.service.impl.WeightSyncRequestServiceImpl;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.JsonMapper;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.StravaActivityMapper;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.StravaAthleteMapper;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.StravaWeightMapper;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaRequestValidator;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaTokenValidator;
import io.github.rosinarasto.sync.adapter.strava.synctask.ActivitiesSyncTask;
import io.github.rosinarasto.sync.adapter.strava.synctask.WeightSyncTask;
import io.github.rosinarasto.sync.adapter.strava.util.RateLimitParser;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaActivitiesCursorRepository;
import io.github.rosinarasto.sync.core.api.ActivitiesSyncTaskService;
import io.github.rosinarasto.sync.core.api.SyncTask;
import io.github.rosinarasto.sync.core.api.WeightSyncTaskService;
import org.mapstruct.factory.Mappers;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.http.HttpClient;
import java.time.Clock;

/**
 * Explicit bean registration for {@code sync-adapter-strava}.
 * <p>
 * Avoids package scanning and also keeps Strava-specific infrastructure beans
 * (HTTP client / JSON mapper) isolated from the application's global beans.
 */
@Configuration
public class SyncAdapterStravaBeansConfiguration {

    // -------------------------------------------------------------------------
    // Strava-specific infrastructure beans
    // -------------------------------------------------------------------------

    @Bean(name = "stravaHttpClient")
    @ConditionalOnMissingBean(name = "stravaHttpClient")
    public HttpClient stravaHttpClient() {
        return HttpClient.newHttpClient();
    }

    @Bean(name = "stravaObjectMapper")
    @ConditionalOnMissingBean(name = "stravaObjectMapper")
    public ObjectMapper stravaObjectMapper() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return objectMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    // -------------------------------------------------------------------------
    // MapStruct mappers
    // -------------------------------------------------------------------------

    @Bean
    @ConditionalOnMissingBean
    public StravaActivityMapper stravaActivityMapper() {
        return Mappers.getMapper(StravaActivityMapper.class);
    }

    @Bean
    @ConditionalOnMissingBean
    public StravaAthleteMapper stravaAthleteMapper() {
        return Mappers.getMapper(StravaAthleteMapper.class);
    }

    @Bean
    @ConditionalOnMissingBean
    public StravaWeightMapper stravaWeightMapper() {
        return Mappers.getMapper(StravaWeightMapper.class);
    }

    // -------------------------------------------------------------------------
    // Low-level utilities / validators
    // -------------------------------------------------------------------------

    @Bean
    @ConditionalOnMissingBean
    public StravaTokenValidator stravaTokenValidator() {
        return new StravaTokenValidator();
    }

    @Bean
    @ConditionalOnMissingBean
    public StravaRequestValidator stravaRequestValidator() {
        return new StravaRequestValidator();
    }

    @Bean
    @ConditionalOnMissingBean
    public StravaRequestFactory stravaRequestFactory() {
        return new StravaRequestFactory();
    }

    @Bean
    @ConditionalOnMissingBean
    public RateLimitParser rateLimitParser(Clock clock) {
        return new RateLimitParser(clock);
    }

    @Bean
    @ConditionalOnMissingBean
    public StravaActivitiesCursorService stravaActivitiesCursorService(
            StravaActivitiesCursorRepository repository,
            Clock clock
    ) {
        return new StravaActivitiesCursorService(repository, clock);
    }

    // -------------------------------------------------------------------------
    // Internal services
    // -------------------------------------------------------------------------

    @Bean
    @ConditionalOnMissingBean
    public JsonMapper jsonMapper(@Qualifier("stravaObjectMapper") ObjectMapper objectMapper) {
        return new JsonMapper(objectMapper);
    }

    @Bean
    @ConditionalOnMissingBean
    public HttpService httpService(
            @Qualifier("stravaHttpClient") HttpClient httpClient,
            io.github.rosinarasto.sync.core.api.RateLimitService rateLimitService,
            RateLimitParser rateLimitParser
    ) {
        return new HttpService(httpClient, rateLimitService, rateLimitParser);
    }

    @Bean
    @ConditionalOnMissingBean
    public StravaAuthClient stravaAuthClient(
            HttpService httpService,
            JsonMapper jsonMapper,
            StravaRequestFactory requestFactory,
            StravaTokenValidator tokenValidator,
            @Value("${strava.clientId}") String clientId,
            @Value("${strava.clientSecret}") String clientSecret,
            @Value("${strava.tokenUrl}") String tokenUrl
    ) {
        return new StravaAuthClient(
                httpService,
                jsonMapper,
                requestFactory,
                tokenValidator,
                clientId,
                clientSecret,
                tokenUrl
        );
    }

    @Bean
    @ConditionalOnMissingBean
    public StravaApiClient stravaApiClient(
            HttpService httpService,
            JsonMapper jsonMapper,
            StravaRequestFactory requestFactory,
            Clock clock,
            StravaPagingProperties pagingProperties,
            StravaTokenValidator stravaTokenValidator,
            StravaRequestValidator stravaRequestValidator
    ) {
        return new StravaApiClient(
                httpService,
                jsonMapper,
                requestFactory,
                clock,
                pagingProperties,
                stravaTokenValidator,
                stravaRequestValidator
        );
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
            io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository tokenRepository,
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
            StravaPagingProperties pagingProperties,
            StravaTokenValidator stravaTokenValidator,
            StravaRequestValidator stravaRequestValidator
    ) {
        return new StravaActivitiesService(apiClient, activityMapper, pagingProperties, stravaTokenValidator, stravaRequestValidator);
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
            io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository tokenRepository,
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
            io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository tokenRepository,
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
            StravaActivitiesService activitiesService,
            io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink dataSink,
            io.github.rosinarasto.sync.core.config.settings.ActivitiesSyncSettings settings,
            io.github.rosinarasto.sync.core.execution.statushandler.ActivitiesSyncTaskStatusHandler statusHandler,
            io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository tokenRepository,
            StravaActivitiesCursorService cursorService
    ) {
        return new ActivitiesSyncTask(
                tokenManagementService,
                activitiesService,
                dataSink,
                settings,
                statusHandler,
                tokenRepository,
                cursorService
        );
    }

    @Bean
    @ConditionalOnMissingBean
    public WeightSyncTask weightSyncTask(
            TokenManagementService tokenManagementService,
            StravaAthleteService athleteService,
            io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink dataSink,
            io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository tokenRepository
    ) {
        return new WeightSyncTask(tokenManagementService, athleteService, dataSink, tokenRepository);
    }
}
