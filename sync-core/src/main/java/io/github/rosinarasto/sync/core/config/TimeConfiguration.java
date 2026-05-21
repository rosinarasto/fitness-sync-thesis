package io.github.rosinarasto.sync.core.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Provides a default time source for sync-core.
 * <p>
 * Exposed as a Spring {@link Bean} so applications embedding sync-core can override it in tests
 * (e.g. by providing {@code Clock.fixed(...)}).
 */
@Configuration
public class TimeConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
