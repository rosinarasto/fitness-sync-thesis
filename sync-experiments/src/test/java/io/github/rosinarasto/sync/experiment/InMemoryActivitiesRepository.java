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

final class InMemoryActivitiesRepository implements ActivitiesSyncTaskStatusRepository {

    private final Map<Long, ActivitiesSyncTaskStatusEntity> statuses = new LinkedHashMap<>();
    private final Map<Long, List<ActivityEvent>> eventsByAthleteId = new LinkedHashMap<>();
    private final Clock clock;

    InMemoryActivitiesRepository(List<ActivitiesSyncTaskStatusEntity> initialStatuses, AthletePopulation population, Clock clock) {
        this.clock = clock;
        for (ActivitiesSyncTaskStatusEntity status : initialStatuses) {
            statuses.put(status.getAthleteId(), status);
            eventsByAthleteId.put(status.getAthleteId(), new ArrayList<>(population.eventsOf(status.getAthleteId())));
        }
    }

    int backlogEventsTotal() {
        return (int) allEvents()
                .filter(ActivityEvent::isBacklogEvent)
                .count();
    }

    int backlogEventsSynced() {
        return (int) allEvents()
                .filter(ActivityEvent::isBacklogEvent)
                .filter(ActivityEvent::isSynced)
                .count();
    }

    int activityEventsTotal(int dayIndex) {
        return (int) allEvents()
                .filter(event -> event.runtimeDayIndex().isPresent())
                .filter(event -> event.runtimeDayIndex().getAsInt() == dayIndex)
                .count();
    }

    int activityEventsSynced(int dayIndex) {
        return (int) allEvents()
                .filter(event -> event.runtimeDayIndex().isPresent())
                .filter(event -> event.runtimeDayIndex().getAsInt() == dayIndex)
                .filter(ActivityEvent::isSynced)
                .count();
    }

    double averageActivitySyncDelayMinutesUpTo(int maxDayIndexInclusive) {
        return allEvents()
                .filter(event -> event.runtimeDayIndex().isPresent())
                .filter(event -> event.runtimeDayIndex().getAsInt() <= maxDayIndexInclusive)
                .filter(ActivityEvent::isSynced)
                .mapToLong(event -> Duration.between(event.availableAt(), event.syncedAt()).toMinutes())
                .average()
                .orElse(0.0);
    }

    double averageActivitySyncDelayMinutes(int dayIndex) {
        return allEvents()
                .filter(event -> event.runtimeDayIndex().isPresent())
                .filter(event -> event.runtimeDayIndex().getAsInt() == dayIndex)
                .filter(ActivityEvent::isSynced)
                .mapToLong(event -> Duration.between(event.availableAt(), event.syncedAt()).toMinutes())
                .average()
                .orElse(0.0);
    }

    double syncedWithin24hPercentUpTo(int maxDayIndexInclusive) {
        int totalEvents = activityEventsTotalUpTo(maxDayIndexInclusive);
        if (totalEvents == 0) {
            return 0.0;
        }
        long syncedWithin = allEvents()
                .filter(event -> event.runtimeDayIndex().isPresent())
                .filter(event -> event.runtimeDayIndex().getAsInt() <= maxDayIndexInclusive)
                .filter(ActivityEvent::isSynced)
                .filter(event -> Duration.between(event.availableAt(), event.syncedAt()).compareTo(ACTIVITY_FRESHNESS_SLA) <= 0)
                .count();
        return syncedWithin * 100.0 / totalEvents;
    }

    double syncedWithin24hPercent(int dayIndex) {
        int totalEvents = activityEventsTotal(dayIndex);
        if (totalEvents == 0) {
            return 0.0;
        }
        long syncedWithin = allEvents()
                .filter(event -> event.runtimeDayIndex().isPresent())
                .filter(event -> event.runtimeDayIndex().getAsInt() == dayIndex)
                .filter(ActivityEvent::isSynced)
                .filter(event -> Duration.between(event.availableAt(), event.syncedAt()).compareTo(ACTIVITY_FRESHNESS_SLA) <= 0)
                .count();
        return syncedWithin * 100.0 / totalEvents;
    }

    private int activityEventsTotalUpTo(int maxDayIndexInclusive) {
        return (int) allEvents()
                .filter(event -> event.runtimeDayIndex().isPresent())
                .filter(event -> event.runtimeDayIndex().getAsInt() <= maxDayIndexInclusive)
                .count();
    }

    private java.util.stream.Stream<ActivityEvent> allEvents() {
        return eventsByAthleteId.values().stream().flatMap(List::stream);
    }

    @Override
    public List<ActivitiesSyncTaskStatusEntity> findAllNonBlocked() {
        return statuses.values().stream()
                .filter(status -> status.getTaskState() == TaskState.ACTIVE)
                .filter(status -> status.getBlockedUntil() == null || !status.getBlockedUntil().isAfter(clock.instant()))
                .toList();
    }

    @Override
    public Optional<ActivitiesSyncTaskStatusEntity> findByAthleteId(Long athleteId) {
        ActivitiesSyncTaskStatusEntity status = statuses.get(athleteId);
        if (status == null) {
            return Optional.empty();
        }
        if (status.getTaskState() != TaskState.ACTIVE) {
            return Optional.empty();
        }
        if (status.getBlockedUntil() != null && status.getBlockedUntil().isAfter(clock.instant())) {
            return Optional.empty();
        }
        return Optional.of(status);
    }

    @Override
    public <S extends ActivitiesSyncTaskStatusEntity> S save(S entity) {
        statuses.put(entity.getAthleteId(), entity);
        return entity;
    }

    @Override
    public List<ActivitiesSyncTaskStatusEntity> findAll() {
        return new ArrayList<>(statuses.values());
    }

    @Override
    public List<ActivitiesSyncTaskStatusEntity> findAllById(Iterable<SyncTaskStatusId> ids) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void flush() {
    }

    @Override
    public <S extends ActivitiesSyncTaskStatusEntity> S saveAndFlush(S entity) {
        return save(entity);
    }

    @Override
    public <S extends ActivitiesSyncTaskStatusEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
        return saveAll(entities);
    }

    @Override
    public void deleteAllInBatch(Iterable<ActivitiesSyncTaskStatusEntity> entities) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void deleteAllByIdInBatch(Iterable<SyncTaskStatusId> ids) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void deleteAllInBatch() {
        throw new UnsupportedOperationException();
    }

    @Override
    public ActivitiesSyncTaskStatusEntity getOne(SyncTaskStatusId syncTaskStatusId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public ActivitiesSyncTaskStatusEntity getById(SyncTaskStatusId syncTaskStatusId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public ActivitiesSyncTaskStatusEntity getReferenceById(SyncTaskStatusId syncTaskStatusId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends ActivitiesSyncTaskStatusEntity> List<S> saveAll(Iterable<S> entities) {
        List<S> saved = new ArrayList<>();
        for (S entity : entities) {
            save(entity);
            saved.add(entity);
        }
        return saved;
    }

    @Override
    public Optional<ActivitiesSyncTaskStatusEntity> findById(SyncTaskStatusId syncTaskStatusId) {
        ActivitiesSyncTaskStatusEntity status = statuses.get(syncTaskStatusId.getAthleteId());
        if (status == null || syncTaskStatusId.getTaskType() != SyncTaskType.ACTIVITIES) {
            return Optional.empty();
        }
        return Optional.of(status);
    }

    @Override
    public boolean existsById(SyncTaskStatusId syncTaskStatusId) {
        return statuses.containsKey(syncTaskStatusId.getAthleteId());
    }

    @Override
    public long count() {
        return statuses.size();
    }

    @Override
    public void deleteById(SyncTaskStatusId syncTaskStatusId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void delete(ActivitiesSyncTaskStatusEntity entity) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void deleteAllById(Iterable<? extends SyncTaskStatusId> ids) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void deleteAll(Iterable<? extends ActivitiesSyncTaskStatusEntity> entities) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void deleteAll() {
        throw new UnsupportedOperationException();
    }

    @Override
    public Page<ActivitiesSyncTaskStatusEntity> findAll(Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<ActivitiesSyncTaskStatusEntity> findAll(Sort sort) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends ActivitiesSyncTaskStatusEntity> Optional<S> findOne(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends ActivitiesSyncTaskStatusEntity> List<S> findAll(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends ActivitiesSyncTaskStatusEntity> List<S> findAll(Example<S> example, Sort sort) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends ActivitiesSyncTaskStatusEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends ActivitiesSyncTaskStatusEntity> long count(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends ActivitiesSyncTaskStatusEntity> boolean exists(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends ActivitiesSyncTaskStatusEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
        throw new UnsupportedOperationException();
    }
}
