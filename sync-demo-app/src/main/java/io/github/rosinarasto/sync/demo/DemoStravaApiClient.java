package io.github.rosinarasto.sync.demo;

import io.github.rosinarasto.sync.adapter.strava.client.StravaApiClient;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaActivitiesResponse;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaActivityResponse;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaAthleteWeightResponse;
import io.github.rosinarasto.sync.core.exception.TransientApiException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.stream.LongStream;

@Component
public class DemoStravaApiClient implements StravaApiClient {

    private final Clock clock;
    private final DemoAthleteRepository athleteRepository;
    private final DemoQuotaService quotaService;
    private final DemoEventService eventService;

    public DemoStravaApiClient(
            Clock clock,
            DemoAthleteRepository athleteRepository,
            DemoQuotaService quotaService,
            DemoEventService eventService
    ) {
        this.clock = clock;
        this.athleteRepository = athleteRepository;
        this.quotaService = quotaService;
        this.eventService = eventService;
    }

    @Override
    public StravaActivitiesResponse[] getActivitiesForAthlete(
            String accessToken,
            int pageNumber,
            Duration lookBackWindow,
            Instant fetchedUntil,
            boolean isUpdate
    ) {
        quotaService.recordOutboundRequest();
        DemoAthleteEntity athlete = athlete(accessToken);
        failIfArmed(athlete, true);

        if (pageNumber > 1 || athlete.getRemainingActivityBacklog() <= 0) {
            eventService.record("Demo Strava LIST_IDS", athlete.getDisplayName() + " returned an empty final page.");
            return new StravaActivitiesResponse[0];
        }

        StravaActivitiesResponse[] responses = LongStream
                .rangeClosed(1, athlete.getRemainingActivityBacklog())
                .mapToObj(sequence -> new StravaActivitiesResponse(
                        activityId(athlete.getAthleteId(), sequence),
                        clock.instant().minus(Duration.ofHours(sequence * 6)).toString()
                ))
                .toArray(StravaActivitiesResponse[]::new);

        eventService.record("Demo Strava LIST_IDS", athlete.getDisplayName() + " returned " + responses.length + " activity ids.");
        return responses;
    }

    @Override
    public StravaActivityResponse fetchActivity(String accessToken, Long id) {
        quotaService.recordOutboundRequest();
        DemoAthleteEntity athlete = athlete(accessToken);
        failIfArmed(athlete, true);

        long sequence = Math.max(1L, id % 1000L);
        Instant start = clock.instant().minus(Duration.ofHours(sequence * 6));
        eventService.record("Demo Strava FETCH_DETAILS", athlete.getDisplayName() + " returned activity " + id + ".");

        return new StravaActivityResponse(
                id,
                420.0 + sequence,
                start.toString(),
                start.toString(),
                sequence % 2 == 0 ? "Ride" : "Run",
                4500.0 + sequence * 950.0,
                40.0 + sequence,
                2.7 + sequence / 10.0,
                5.8 + sequence / 10.0,
                1800.0 + sequence * 120.0
        );
    }

    @Override
    public StravaAthleteWeightResponse fetchAthleteWeight(String accessToken) {
        quotaService.recordOutboundRequest();
        DemoAthleteEntity athlete = athlete(accessToken);
        failIfArmed(athlete, false);
        eventService.record("Demo Strava WEIGHT", athlete.getDisplayName() + " returned " + athlete.getCurrentWeightKg() + " kg.");
        return new StravaAthleteWeightResponse(athlete.getCurrentWeightKg());
    }

    private DemoAthleteEntity athlete(String accessToken) {
        Long athleteId = Long.parseLong(accessToken.substring(accessToken.lastIndexOf('-') + 1));
        return athleteRepository.findById(athleteId)
                .orElseThrow(() -> new IllegalArgumentException("Demo athlete does not exist: " + athleteId));
    }

    private void failIfArmed(DemoAthleteEntity athlete, boolean activities) {
        if (activities && athlete.isFailNextActivities()) {
            athlete.setFailNextActivities(false);
            athleteRepository.save(athlete);
            eventService.record("Demo Strava failure", athlete.getDisplayName() + " returned a temporary activities error.");
            throw new TransientApiException("Demo Strava activities API returned 503");
        }
        if (!activities && athlete.isFailNextWeight()) {
            athlete.setFailNextWeight(false);
            athleteRepository.save(athlete);
            eventService.record("Demo Strava failure", athlete.getDisplayName() + " returned a temporary weight error.");
            throw new TransientApiException("Demo Strava athlete API returned 503");
        }
    }

    private long activityId(Long athleteId, long sequence) {
        return athleteId * 1000 + sequence;
    }
}
