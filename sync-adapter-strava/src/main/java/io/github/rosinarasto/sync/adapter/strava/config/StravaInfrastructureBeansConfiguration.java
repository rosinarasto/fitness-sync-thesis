package io.github.rosinarasto.sync.adapter.strava.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.github.rosinarasto.sync.adapter.strava.client.impl.request.StravaRequestFactory;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaActivitiesCursorRepository;
import io.github.rosinarasto.sync.adapter.strava.service.HttpService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesCursorService;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.JsonMapper;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.StravaActivityMapper;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.StravaAthleteMapper;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.StravaWeightMapper;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaRequestValidator;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaTokenValidator;
import io.github.rosinarasto.sync.adapter.strava.util.RateLimitParser;
import org.mapstruct.factory.Mappers;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;

/**
 * Strava-specific infrastructure beans (HTTP client, JSON mapper, validators, low-level utilities).
 */
@Configuration(proxyBeanMethods = false)
public class StravaInfrastructureBeansConfiguration {

    @Bean(name = "stravaHttpClient")
    @ConditionalOnMissingBean(name = "stravaHttpClient")
    public HttpClient stravaHttpClient() {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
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
            @Qualifier("stravaHttpClient") HttpClient httpClient
    ) {
        return new HttpService(httpClient);
    }
}
