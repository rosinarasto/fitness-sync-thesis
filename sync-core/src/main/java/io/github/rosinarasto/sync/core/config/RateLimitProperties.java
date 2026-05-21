package io.github.rosinarasto.sync.core.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration properties for outbound API rate-limit planning.
 */
@ConfigurationProperties(prefix = "sync.rate-limit")
public record RateLimitProperties(
        @DefaultValue("3") Integer safetyBuffer
) {
}