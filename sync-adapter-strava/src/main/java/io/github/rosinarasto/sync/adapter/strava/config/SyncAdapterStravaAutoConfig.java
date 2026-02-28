package io.github.rosinarasto.sync.adapter.strava.config;

import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@EnableJpaRepositories("io.github.rosinarasto.sync.adapter.strava.jpa.repository")
@EntityScan("io.github.rosinarasto.sync.adapter.strava.jpa.entity")
@ComponentScan("io.github.rosinarasto.sync.adapter.strava")
public class SyncAdapterStravaAutoConfig {
}
