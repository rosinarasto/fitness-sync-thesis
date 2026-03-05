package io.github.rosinarasto.sync.adapter.strava;

import io.github.rosinarasto.sync.adapter.strava.config.StravaPagingProperties;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;

@AutoConfiguration
@AutoConfigurationPackage
@Import(SyncAdapterStravaBeansConfiguration.class)
@EnableConfigurationProperties(StravaPagingProperties.class)
public class SyncAdapterStravaAutoConfig {
}
