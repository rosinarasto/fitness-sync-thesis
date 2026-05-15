package io.github.rosinarasto.sync.experiment;

import io.github.rosinarasto.sync.adapter.strava.api.*;
import io.github.rosinarasto.sync.adapter.strava.client.*;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.*;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.*;
import io.github.rosinarasto.sync.adapter.strava.model.*;
import io.github.rosinarasto.sync.adapter.strava.model.dto.*;
import io.github.rosinarasto.sync.adapter.strava.model.response.*;
import io.github.rosinarasto.sync.adapter.strava.service.mapper.*;
import io.github.rosinarasto.sync.adapter.strava.synctask.activities.*;
import io.github.rosinarasto.sync.core.api.*;
import io.github.rosinarasto.sync.core.execution.statushandler.*;
import io.github.rosinarasto.sync.core.jpa.entity.*;
import io.github.rosinarasto.sync.core.jpa.entity.id.*;
import io.github.rosinarasto.sync.core.jpa.repository.*;
import io.github.rosinarasto.sync.core.model.*;
import org.springframework.data.domain.*;
import org.springframework.data.repository.query.FluentQuery;

import java.time.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static io.github.rosinarasto.sync.experiment.ExperimentConfig.*;

final class SimulatedStravaReadBudget {

    private static final Duration SHORT_WINDOW = Duration.ofMinutes(15);

    private final Clock clock;
    private final int shortLimit;
    private final int dailyLimit;
    private Instant shortWindowStart;
    private LocalDate usageDayUtc;
    private int shortUsage;
    private int dailyUsage;

    SimulatedStravaReadBudget(Clock clock, int shortLimit, int dailyLimit) {
        this.clock = clock;
        this.shortLimit = shortLimit;
        this.dailyLimit = dailyLimit;
        refreshWindows();
    }

    boolean tryConsume() {
        refreshWindows();
        if (shortUsage >= shortLimit || dailyUsage >= dailyLimit) {
            return false;
        }
        shortUsage++;
        dailyUsage++;
        return true;
    }

    RateLimitSnapshot snapshot() {
        refreshWindows();
        RateLimitWindow readWindow = new RateLimitWindow(shortLimit, dailyLimit, shortUsage, dailyUsage);
        return new RateLimitSnapshot(Optional.empty(), Optional.of(readWindow), clock.instant());
    }

    private void refreshWindows() {
        Instant now = clock.instant();
        if (shortWindowStart == null || now.isBefore(shortWindowStart) || !now.isBefore(shortWindowStart.plus(SHORT_WINDOW))) {
            long elapsedShortWindows = shortWindowStart == null ? 0L : Duration.between(shortWindowStart, now).toMinutes() / SHORT_WINDOW.toMinutes();
            shortWindowStart = shortWindowStart == null ? now : shortWindowStart.plus(SHORT_WINDOW.multipliedBy(Math.max(1L, elapsedShortWindows)));
            shortUsage = 0;
        }

        LocalDate currentDayUtc = now.atZone(ZoneOffset.UTC).toLocalDate();
        if (usageDayUtc == null || !usageDayUtc.equals(currentDayUtc)) {
            usageDayUtc = currentDayUtc;
            dailyUsage = 0;
        }
    }
}
