package io.github.rosinarasto.sync.adapter.strava.util;

import io.github.rosinarasto.sync.core.model.RateLimitSnapshot;
import io.github.rosinarasto.sync.core.model.RateLimitWindow;
import org.springframework.stereotype.Component;

import java.net.http.HttpHeaders;
import java.time.Clock;
import java.util.Optional;

/**
 * Parses Strava rate-limit headers.
 */
@Component
public final class RateLimitParser {

    private final Clock clock;

    public RateLimitParser(Clock clock) {
        this.clock = clock;
    }

    /**
     * Parses Strava rate-limit headers into a {@link RateLimitSnapshot}.
     * <p>
     * Strava exposes both general and read rate-limits (with windowed limits/usages). If none of the expected headers
     * are present, this returns {@link Optional#empty()}.
     *
     * @param headers HTTP response headers
     * @return optional snapshot
     */
    public Optional<RateLimitSnapshot> parse(HttpHeaders headers) {

        var generalLimit = parseWindow(
                headers,
                "x-ratelimit-limit",
                "x-ratelimit-usage"
        );

        var readLimit = parseWindow(
                headers,
                "x-readratelimit-limit",
                "x-readratelimit-usage"
        );

        if (generalLimit.isEmpty() && readLimit.isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(
                new RateLimitSnapshot(
                        generalLimit.orElse(null),
                        readLimit.orElse(null),
                        clock.instant()
                )
        );
    }

    private static Optional<RateLimitWindow> parseWindow(
            HttpHeaders headers,
            String limitHeader,
            String usageHeader
    ) {
        var limit = headers.firstValue(limitHeader);
        var usage = headers.firstValue(usageHeader);

        if (limit.isEmpty() || usage.isEmpty()) {
            return Optional.empty();
        }

        int[] limits = parsePair(limit.get());
        int[] usages = parsePair(usage.get());

        return Optional.of(
                new RateLimitWindow(
                        limits[0],
                        limits[1],
                        usages[0],
                        usages[1]
                )
        );
    }

    private static int[] parsePair(String value) {
        String[] parts = value.split(",");
        return new int[]{
                Integer.parseInt(parts[0].trim()),
                Integer.parseInt(parts[1].trim())
        };
    }
}
