package io.github.rosinarasto.sync.adapter.strava;

import io.github.rosinarasto.sync.adapter.strava.config.StravaAdapterBeansConfiguration;
import io.github.rosinarasto.sync.adapter.strava.config.StravaClientsBeansConfiguration;
import io.github.rosinarasto.sync.adapter.strava.config.StravaInfrastructureBeansConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * Explicit bean registration for {@code sync-adapter-strava}.
 * <p>
 * Avoids package scanning and also keeps Strava-specific infrastructure beans
 * (HTTP client / JSON mapper) isolated from the application's global beans.
 */
@Configuration(proxyBeanMethods = false)
@Import({
        StravaInfrastructureBeansConfiguration.class,
        StravaClientsBeansConfiguration.class,
        StravaAdapterBeansConfiguration.class
})
public class SyncAdapterStravaBeansConfiguration {
}
