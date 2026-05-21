package io.github.rosinarasto.sync.demo;

import io.github.rosinarasto.sync.core.api.RateLimitService;
import io.github.rosinarasto.sync.core.model.RateLimitSnapshot;
import io.github.rosinarasto.sync.core.model.RateLimitWindow;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Optional;

@Service
public class DemoQuotaService {

    private static final int SHORT_LIMIT = 100;
    private static final int DAILY_LIMIT = 1000;

    private final Clock clock;
    private final RateLimitService rateLimitService;

    private int shortUsage;
    private int dailyUsage;

    public DemoQuotaService(Clock clock, RateLimitService rateLimitService) {
        this.clock = clock;
        this.rateLimitService = rateLimitService;
    }

    public synchronized void reset() {
        shortUsage = 2;
        dailyUsage = 120;
        publish();
    }

    public synchronized void recordOutboundRequest() {
        shortUsage++;
        dailyUsage++;
        publish();
    }

    public synchronized QuotaSnapshot snapshot() {
        return new QuotaSnapshot(SHORT_LIMIT, shortUsage, DAILY_LIMIT, dailyUsage);
    }

    private void publish() {
        rateLimitService.update(new RateLimitSnapshot(
                Optional.empty(),
                Optional.of(new RateLimitWindow(SHORT_LIMIT, DAILY_LIMIT, shortUsage, dailyUsage)),
                clock.instant()
        ));
    }

    public record QuotaSnapshot(int shortLimit, int shortUsage, int dailyLimit, int dailyUsage) {
    }
}
