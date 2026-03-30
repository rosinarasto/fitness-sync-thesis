package io.github.rosinarasto.sync.adapter.strava.config;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.lang.NonNull;
import org.springframework.util.StringUtils;

/**
 * Matches when the Strava adapter is enabled and both client credentials are configured.
 */
public class EnabledStravaAdapterCondition implements Condition {

    private static final String ENABLED_PROPERTY = "sync.adapter.strava.enabled";
    private static final String CLIENT_ID_PROPERTY = "strava.clientId";
    private static final String CLIENT_SECRET_PROPERTY = "strava.clientSecret";

    @Override
    public boolean matches(ConditionContext context, @NonNull AnnotatedTypeMetadata metadata) {
        String enabled = context.getEnvironment().getProperty(ENABLED_PROPERTY);
        if (enabled != null && !Boolean.parseBoolean(enabled)) {
            return false;
        }

        String clientId = context.getEnvironment().getProperty(CLIENT_ID_PROPERTY);
        String clientSecret = context.getEnvironment().getProperty(CLIENT_SECRET_PROPERTY);

        return StringUtils.hasText(clientId) && StringUtils.hasText(clientSecret);
    }
}