package io.github.rosinarasto.sync.core.config.settings;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Default settings for sync-core.
 * <p>
 * Applications embedding sync-core may override these beans (e.g. via Spring Boot
 * {@code @ConfigurationProperties}) to tune behavior per environment.
 */
@Configuration
public class SyncCoreSettingsConfiguration {

    @Bean
    public ActivitiesSyncSettings activitiesSyncSettings() {
        return ActivitiesSyncSettings.defaults();
    }

    @Bean
    public RateLimitSettings rateLimitSettings() {
        return RateLimitSettings.defaults();
    }

    @Bean
    public SyncScoringSettings syncScoringSettings() {
        return SyncScoringSettings.defaults();
    }
}
