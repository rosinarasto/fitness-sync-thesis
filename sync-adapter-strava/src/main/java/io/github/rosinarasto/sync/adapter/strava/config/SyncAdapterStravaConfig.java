package io.github.rosinarasto.sync.adapter.strava.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.http.HttpClient;

/**
 * Default settings for sync-adapter-strava.
 * <p>
 * Applications embedding sync-adapter-strava may override these beans (e.g. via Spring Boot
 * {@code @ConfigurationProperties}) to tune behavior per environment.
 */
@Configuration
public class SyncAdapterStravaConfig {

    @Bean("syncStravaAdapterHttpClient")
    public HttpClient httpClient() {
        return HttpClient.newHttpClient();
    }

    @Bean("syncStravaAdapterObjectMapper")
    public ObjectMapper objectMapper() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        return objectMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }
}
