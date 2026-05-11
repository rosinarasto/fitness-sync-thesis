package io.github.rosinarasto.sync.demo;

import io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaAthleteWeightDto;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneOffset;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class DemoStravaDataSink implements StravaDataSink {

    private final DemoActivityRepository activityRepository;
    private final DemoWeightRepository weightRepository;
    private final DemoEventService eventService;

    public DemoStravaDataSink(
            DemoActivityRepository activityRepository,
            DemoWeightRepository weightRepository,
            DemoEventService eventService
    ) {
        this.activityRepository = activityRepository;
        this.weightRepository = weightRepository;
        this.eventService = eventService;
    }

    @Override
    public Set<Long> findExistingActivityIds(Long athleteId, Collection<Long> stravaActivityIds) {
        Set<String> externalIds = stravaActivityIds.stream()
                .map(String::valueOf)
                .collect(Collectors.toSet());

        return activityRepository.findByAthleteIdAndExternalIdIn(athleteId, externalIds).stream()
                .map(DemoActivityEntity::getExternalId)
                .map(Long::valueOf)
                .collect(Collectors.toSet());
    }

    @Override
    @Transactional
    public void persistActivity(Long athleteId, StravaActivityDto activity, boolean isUpdate) {
        String externalId = String.valueOf(activity.stravaId());
        if (activityRepository.existsByAthleteIdAndExternalId(athleteId, externalId)) {
            eventService.record("Sink activity skipped", "Activity " + externalId + " already exists for athlete " + athleteId + ".");
            return;
        }

        activityRepository.save(new DemoActivityEntity(
                athleteId,
                externalId,
                activity.sportType() + " " + activity.stravaId(),
                activity.distance() == null ? 0.0 : activity.distance() / 1000.0,
                activity.startDate()
        ));
        eventService.record("Sink activity persisted", "Stored activity " + externalId + " for athlete " + athleteId + ".");
    }

    @Override
    @Transactional
    public void persistWeight(StravaAthleteWeightDto weight) {
        weightRepository.save(new DemoWeightEntity(
                weight.athleteId(),
                weight.weight(),
                weight.date().atStartOfDay().toInstant(ZoneOffset.UTC)
        ));
        eventService.record("Sink weight persisted", "Stored " + weight.weight() + " kg for athlete " + weight.athleteId() + ".");
    }
}

