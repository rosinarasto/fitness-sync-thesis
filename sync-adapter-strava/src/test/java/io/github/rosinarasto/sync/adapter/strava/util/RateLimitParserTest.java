package io.github.rosinarasto.sync.adapter.strava.util;

import io.github.rosinarasto.sync.core.model.RateLimitSnapshot;
import io.github.rosinarasto.sync.core.model.RateLimitWindow;
import org.junit.jupiter.api.Test;

import java.net.http.HttpHeaders;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimitParserTest {

    @Test
    void parse_returnsEmptyWhenNoExpectedHeadersPresent() {
        var parser = new RateLimitParser(Clock.systemUTC());
        var headers = HttpHeaders.of(Map.of(), (k, v) -> true);

        assertTrue(parser.parse(headers).isEmpty());
    }

    @Test
    void parse_parsesGeneralAndReadWindowsAndUsesClockInstant() {
        Instant now = Instant.parse("2024-01-01T00:00:00Z");
        var parser = new RateLimitParser(Clock.fixed(now, ZoneOffset.UTC));

        var headers = HttpHeaders.of(
                Map.of(
                        "x-ratelimit-limit", List.of("100, 1000"),
                        "x-ratelimit-usage", List.of("1, 2"),
                        "x-readratelimit-limit", List.of("300, 3000"),
                        "x-readratelimit-usage", List.of("3, 4")
                ),
                (k, v) -> true
        );

        RateLimitSnapshot snapshot = parser.parse(headers).orElseThrow();

        assertEquals(now, snapshot.receivedAt());
        assertEquals(
                new RateLimitWindow(100, 1000, 1, 2),
                snapshot.general().orElseThrow()
        );
        assertEquals(
                new RateLimitWindow(300, 3000, 3, 4),
                snapshot.read().orElseThrow()
        );
    }
}
