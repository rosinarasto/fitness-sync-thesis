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

final class FakeStravaApiClient implements StravaApiClient {

    private final AthletePopulation population;
    private final FakeStravaDataSink dataSink;
    private final SimulatedStravaReadBudget budget;
    private final ExecutionStats executionStats;
    private final RateLimitService rateLimitService;
    private final Clock clock;

    FakeStravaApiClient(
            AthletePopulation population,
            FakeStravaDataSink dataSink,
            SimulatedStravaReadBudget budget,
            ExecutionStats executionStats,
            RateLimitService rateLimitService,
            Clock clock
    ) {
        this.population = population;
        this.dataSink = dataSink;
        this.budget = budget;
        this.executionStats = executionStats;
        this.rateLimitService = rateLimitService;
        this.clock = clock;
    }

    @Override
    public StravaActivitiesResponse[] getActivitiesForAthlete(
            String accessToken,
            int pageNumber,
            Duration lookBackWindow,
            Instant fetchedUntil,
            boolean isUpdate
    ) {
        consumeOrThrow();
        long athleteId = athleteIdFromToken(accessToken);
        Instant now = clock.instant();
        Instant after = resolveAfter(now, lookBackWindow, fetchedUntil, isUpdate);
        List<ActivityEvent> visibleEvents = population.eventsOf(athleteId).stream()
                .filter(event -> !event.availableAt().isAfter(now))
                .filter(event -> !event.availableAt().isBefore(after))
                .sorted(Comparator.comparing(ActivityEvent::availableAt).reversed())
                .toList();

        int fromIndex = Math.max(0, (pageNumber - 1) * SIMULATED_ACTIVITIES_PER_PAGE);
        List<ActivityEvent> pageEvents = fromIndex >= visibleEvents.size()
                ? List.of()
                : visibleEvents.subList(fromIndex, Math.min(visibleEvents.size(), fromIndex + SIMULATED_ACTIVITIES_PER_PAGE));

        List<Long> pageIds = pageEvents.stream().map(ActivityEvent::eventId).toList();
        boolean activeDataPresent = isUpdate
                ? !pageIds.isEmpty()
                : pageIds.stream().anyMatch(eventId -> !dataSink.isPersisted(athleteId, eventId));
        boolean emptyPage = pageIds.isEmpty();
        boolean persistedOnly = !emptyPage && !activeDataPresent;
        boolean futureActivityToday = emptyPage && population.hasFutureActivityToday(athleteId, now);
        boolean noActivityToday = emptyPage && !futureActivityToday;

        executionStats.recordRequest(now, activeDataPresent, emptyPage, persistedOnly, noActivityToday, futureActivityToday);
        rateLimitService.update(budget.snapshot());

        return pageEvents.stream()
                .map(event -> new StravaActivitiesResponse(event.eventId(), event.availableAt().toString()))
                .toArray(StravaActivitiesResponse[]::new);
    }

    @Override
    public StravaActivityResponse fetchActivity(String accessToken, Long id) {
        consumeOrThrow();
        ActivityEvent event = population.eventById(id)
                .orElseThrow(() -> new IllegalArgumentException("Unknown activityId=" + id));
        Instant now = clock.instant();
        executionStats.recordRequest(now, true, false, false, false, false);
        rateLimitService.update(budget.snapshot());

        String instant = event.availableAt().toString();
        String localDateTime = event.availableAt().atZone(ZoneOffset.UTC).toLocalDateTime().toString();
        return new StravaActivityResponse(id, 100.0, instant, localDateTime, "Run", 1000.0, 10.0, 3.5, 5.0, 1800.0);
    }

    @Override
    public StravaAthleteWeightResponse fetchAthleteWeight(String accessToken) {
        consumeOrThrow();
        executionStats.recordRequest(clock.instant(), true, false, false, false, false);
        rateLimitService.update(budget.snapshot());
        return new StravaAthleteWeightResponse(70.0);
    }

    private void consumeOrThrow() {
        if (!budget.tryConsume()) {
            executionStats.recordRateLimitExceeded(clock.instant());
            throw new io.github.rosinarasto.sync.core.exception.RateLimitExceededException("mocked 429");
        }
    }

    private Instant resolveAfter(Instant now, Duration lookBackWindow, Instant fetchedUntil, boolean isUpdate) {
        if (isUpdate || fetchedUntil == null) {
            return now.minus(lookBackWindow);
        }
        Instant after = fetchedUntil.minus(lookBackWindow);
        return after.isAfter(now) ? now : after;
    }

    private long athleteIdFromToken(String accessToken) {
        return Long.parseLong(accessToken.substring(accessToken.indexOf('-') + 1));
    }
}
