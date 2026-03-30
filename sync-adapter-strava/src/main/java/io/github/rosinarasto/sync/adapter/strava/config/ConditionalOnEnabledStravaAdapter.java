package io.github.rosinarasto.sync.adapter.strava.config;

import org.springframework.context.annotation.Conditional;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Enables Strava adapter beans only when the adapter feature is enabled and required credentials are present.
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Conditional(EnabledStravaAdapterCondition.class)
public @interface ConditionalOnEnabledStravaAdapter {
}