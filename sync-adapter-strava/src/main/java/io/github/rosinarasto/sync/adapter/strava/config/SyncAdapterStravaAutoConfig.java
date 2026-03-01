package io.github.rosinarasto.sync.adapter.strava.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import java.time.Clock;

@AutoConfiguration
@EnableJpaRepositories("io.github.rosinarasto.sync.adapter.strava.jpa.repository")
@EntityScan("io.github.rosinarasto.sync.adapter.strava.jpa.entity")
@ComponentScan("io.github.rosinarasto.sync.adapter.strava")
public class SyncAdapterStravaAutoConfig {
}
