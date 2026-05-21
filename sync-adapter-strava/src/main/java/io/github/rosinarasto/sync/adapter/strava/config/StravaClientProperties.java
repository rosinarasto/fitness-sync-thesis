package io.github.rosinarasto.sync.adapter.strava.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for Strava OAuth client credentials.
 */
@ConfigurationProperties(prefix = "strava")
public record StravaClientProperties(
        String clientId,
        String clientSecret
) {
}