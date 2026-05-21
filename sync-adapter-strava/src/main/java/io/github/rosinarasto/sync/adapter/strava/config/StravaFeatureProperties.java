package io.github.rosinarasto.sync.adapter.strava.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Feature toggle properties for enabling or disabling the Strava adapter.
 */
@ConfigurationProperties(prefix = "sync.adapter.strava")
public record StravaFeatureProperties(
        @DefaultValue("true") boolean enabled
) {
}