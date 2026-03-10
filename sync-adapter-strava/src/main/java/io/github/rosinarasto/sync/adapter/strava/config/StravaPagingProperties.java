package io.github.rosinarasto.sync.adapter.strava.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration properties for Strava paging.
 */
@ConfigurationProperties(prefix = "strava.paging")
public record StravaPagingProperties(
        @DefaultValue("6") int maxPages,
        @DefaultValue("200") int recordsPerPage
) {
}
