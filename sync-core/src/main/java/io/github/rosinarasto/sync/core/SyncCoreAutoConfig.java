package io.github.rosinarasto.sync.core;

import io.github.rosinarasto.sync.core.config.RateLimitProperties;
import io.github.rosinarasto.sync.core.config.SyncScoringProperties;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;

@AutoConfiguration
@AutoConfigurationPackage
@Import(SyncCoreBeansConfiguration.class)
@EnableConfigurationProperties({SyncScoringProperties.class, RateLimitProperties.class})
public class SyncCoreAutoConfig {
}
