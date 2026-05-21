package io.github.rosinarasto.sync.adapter.strava.config;

import io.github.rosinarasto.sync.adapter.strava.client.StravaApiClient;
import io.github.rosinarasto.sync.adapter.strava.client.StravaAuthClient;
import io.github.rosinarasto.sync.adapter.strava.client.impl.StravaApiClientImpl;
import io.github.rosinarasto.sync.adapter.strava.client.impl.StravaAuthClientImpl;
import io.github.rosinarasto.sync.adapter.strava.client.impl.request.StravaRequestFactory;
import io.github.rosinarasto.sync.adapter.strava.service.HttpService;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.JsonMapper;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaRequestValidator;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaTokenValidator;
import io.github.rosinarasto.sync.adapter.strava.util.RateLimitParser;
import io.github.rosinarasto.sync.core.api.RateLimitService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Strava HTTP clients (OAuth client + API client).
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnEnabledStravaAdapter
public class StravaClientsBeansConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public StravaAuthClient stravaAuthClient(
            HttpService httpService,
            JsonMapper jsonMapper,
            StravaRequestFactory requestFactory,
            StravaTokenValidator tokenValidator,
            StravaClientProperties clientProperties
    ) {
        return new StravaAuthClientImpl(
                httpService,
                jsonMapper,
                requestFactory,
                tokenValidator,
                clientProperties
        );
    }

    @Bean
    @ConditionalOnMissingBean
    public StravaApiClient stravaApiClient(
            HttpService httpService,
            JsonMapper jsonMapper,
            Clock clock,
            RateLimitParser rateLimitParser,
            RateLimitService rateLimitService,
            StravaTokenValidator stravaTokenValidator,
            StravaRequestFactory requestFactory,
            StravaRequestValidator stravaRequestValidator
    ) {
        return new StravaApiClientImpl(
                httpService,
                jsonMapper,
                clock,
                rateLimitParser,
                rateLimitService,
                requestFactory,
                stravaTokenValidator,
                stravaRequestValidator
        );
    }
}
