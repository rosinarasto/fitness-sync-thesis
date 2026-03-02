package io.github.rosinarasto.sync.adapter.strava.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@AutoConfiguration
@EnableJpaRepositories("io.github.rosinarasto.sync.adapter.strava.jpa.repository")
@EntityScan("io.github.rosinarasto.sync.adapter.strava.jpa.entity")
@ComponentScan("io.github.rosinarasto.sync.adapter.strava")
@EnableConfigurationProperties(StravaPagingProperties.class)
public class SyncAdapterStravaAutoConfig {
}
