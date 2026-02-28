package io.github.rosinarasto.sync.core.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@AutoConfiguration
@EnableJpaRepositories("io.github.rosinarasto.sync.core.jpa.repository")
@EntityScan("io.github.rosinarasto.sync.core.jpa.entity")
@ComponentScan("io.github.rosinarasto.sync.core")
public class SyncCoreAutoConfig {
}
