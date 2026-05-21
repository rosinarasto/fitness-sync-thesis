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

final class FakeStravaDataSink implements StravaDataSink {

    private final AthletePopulation population;
    private final Clock clock;
    private final Map<Long, Set<Long>> persistedIdsByAthleteId = new LinkedHashMap<>();

    FakeStravaDataSink(AthletePopulation population, Clock clock, StartCondition startCondition) {
        this.population = population;
        this.clock = clock;
        if (startCondition == StartCondition.STEADY_STATE) {
            preloadPersistedHistory();
        }
    }

    @Override
    public Set<Long> findExistingActivityIds(Long athleteId, Collection<Long> stravaActivityIds) {
        Set<Long> persisted = persistedIdsByAthleteId.getOrDefault(athleteId, Set.of());
        return stravaActivityIds.stream()
                .filter(persisted::contains)
                .collect(Collectors.toSet());
    }

    @Override
    public void persistActivity(Long athleteId, io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto activity, boolean isUpdate) {
        population.eventById(activity.stravaId())
                .ifPresent(event -> event.markSynced(clock.instant()));
        persistedIdsByAthleteId.computeIfAbsent(athleteId, ignored -> new LinkedHashSet<>()).add(activity.stravaId());
    }

    @Override
    public void persistWeight(io.github.rosinarasto.sync.adapter.strava.model.dto.StravaAthleteWeightDto weight) {
    }

    boolean isPersisted(Long athleteId, Long activityId) {
        return persistedIdsByAthleteId.getOrDefault(athleteId, Set.of()).contains(activityId);
    }

    private void preloadPersistedHistory() {
        for (Map.Entry<Long, List<ActivityEvent>> entry : population.eventsByAthleteId().entrySet()) {
            Long athleteId = entry.getKey();
            Set<Long> persistedIds = persistedIdsByAthleteId.computeIfAbsent(athleteId, ignored -> new LinkedHashSet<>());
            for (ActivityEvent event : entry.getValue()) {
                if (!event.isBacklogEvent()) {
                    continue;
                }
                event.markSynced(event.availableAt());
                persistedIds.add(event.eventId());
            }
        }
    }
}
