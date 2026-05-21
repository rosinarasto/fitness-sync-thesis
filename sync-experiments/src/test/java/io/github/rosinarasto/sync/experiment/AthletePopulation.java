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

record AthletePopulation(
        int athleteCount,
        ActivityPattern activityPattern,
        Map<Long, AthleteProfile> profilesByAthleteId,
        Map<Long, List<ActivityEvent>> eventsByAthleteId
) {
    AthleteProfile profileOf(Long athleteId) {
        return profilesByAthleteId.get(athleteId);
    }

    List<ActivityEvent> eventsOf(Long athleteId) {
        return eventsByAthleteId.getOrDefault(athleteId, List.of());
    }

    boolean hasFutureActivityToday(Long athleteId, Instant now) {
        Instant dayStart = now.atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant nextDayStart = dayStart.plus(Duration.ofDays(1));
        return eventsOf(athleteId).stream()
                .filter(event -> !event.availableAt().isBefore(dayStart))
                .filter(event -> event.availableAt().isBefore(nextDayStart))
                .anyMatch(event -> event.availableAt().isAfter(now));
    }

    Optional<ActivityEvent> eventById(Long eventId) {
        return eventsByAthleteId.values().stream()
                .flatMap(List::stream)
                .filter(event -> Objects.equals(event.eventId(), eventId))
                .findFirst();
    }
}
