package io.github.rosinarasto.sync.adapter.strava.config;

import io.github.rosinarasto.sync.adapter.strava.client.StravaApiClient;
import io.github.rosinarasto.sync.adapter.strava.client.StravaAuthClient;
import io.github.rosinarasto.sync.adapter.strava.client.request.StravaRequestFactory;
import io.github.rosinarasto.sync.adapter.strava.service.HttpService;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.JsonMapper;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaRequestValidator;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaTokenValidator;
import io.github.rosinarasto.sync.adapter.strava.util.RateLimitParser;
import io.github.rosinarasto.sync.core.api.RateLimitService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Strava HTTP clients (OAuth client + API client).
 */
@Configuration(proxyBeanMethods = false)
public class StravaClientsBeansConfiguration {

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
            Clock clock,
            RateLimitParser rateLimitParser,
            RateLimitService rateLimitService,
            StravaPagingProperties pagingProperties,
            StravaTokenValidator stravaTokenValidator,
            StravaRequestFactory requestFactory,
            StravaRequestValidator stravaRequestValidator
    ) {
        return new StravaApiClient(
                httpService,
                jsonMapper,
                clock,
                rateLimitParser,
                rateLimitService,
                pagingProperties,
                requestFactory,
                stravaTokenValidator,
                stravaRequestValidator
        );
    }
}
