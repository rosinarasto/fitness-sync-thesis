package io.github.rosinarasto.sync.core.config.settings;

import io.github.rosinarasto.sync.core.config.RateLimitProperties;
import io.github.rosinarasto.sync.core.config.SyncScoringProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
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
    @ConditionalOnMissingBean
    public RateLimitSettings rateLimitSettings(RateLimitProperties props) {
        return new RateLimitSettings(props.safetyBuffer());
    }

    @Bean
    @ConditionalOnMissingBean
    public ActivitiesSyncSettings activitiesSyncSettings() {
        return ActivitiesSyncSettings.defaults();
    }

    @Bean
    @ConditionalOnMissingBean
    public SyncScoringSettings syncScoringSettings(SyncScoringProperties props) {
        return new SyncScoringSettings(
                props.baseScore(),
                props.failurePenalty(),
                props.priorityBoostMultiplier(),
                props.staleSuccessStep(),
                props.staleSuccessCap(),
                props.staleSuccessRewardPerStep(),
                props.recentAttemptThreshold(),
                props.recentAttemptPenalty()
        );
    }
}
