package io.github.rosinarasto.sync.adapter.strava.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for Strava paging.
 */
@ConfigurationProperties(prefix = "strava.paging")
public record StravaPagingProperties(
        int maxPages,
        int recordsPerPage
) {

    public StravaPagingProperties() {
        this(6, 200);
    }
}
