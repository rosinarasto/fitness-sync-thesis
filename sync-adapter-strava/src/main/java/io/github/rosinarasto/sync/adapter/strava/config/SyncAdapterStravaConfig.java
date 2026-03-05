package io.github.rosinarasto.sync.adapter.strava.config;

import org.springframework.context.annotation.Configuration;

/**
 * Default settings for sync-adapter-strava.
 * <p>
 * Applications embedding sync-adapter-strava may override these beans (e.g. via Spring Boot
 * {@code @ConfigurationProperties}) to tune behavior per environment.
 */
// Intentionally left blank.
//
// NOTE: The adapter's beans are registered explicitly from
// io.github.rosinarasto.sync.adapter.strava.SyncAdapterStravaBeansConfiguration
// (starter-style) to avoid broad component scanning and to prevent collisions
// with application-wide beans (e.g. global ObjectMapper).
@Configuration
public class SyncAdapterStravaConfig {
}
