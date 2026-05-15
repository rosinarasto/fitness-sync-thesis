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

final class InMemoryStravaActivitiesCursorRepository implements StravaActivitiesCursorRepository {

    private final Map<Long, StravaActivitiesCursorEntity> cursors = new LinkedHashMap<>();

    @Override
    public Optional<StravaActivitiesCursorEntity> findWithPendingIdsByAthleteId(Long athleteId) {
        return Optional.ofNullable(cursors.get(athleteId));
    }

    @Override
    public void deleteAllByAthleteIdIn(Collection<Long> athleteId) {
        athleteId.forEach(cursors::remove);
    }

    @Override
    public List<StravaActivitiesCursorEntity> findAll() {
        return new ArrayList<>(cursors.values());
    }

    @Override
    public List<StravaActivitiesCursorEntity> findAllById(Iterable<Long> ids) {
        List<StravaActivitiesCursorEntity> found = new ArrayList<>();
        for (Long id : ids) {
            StravaActivitiesCursorEntity cursor = cursors.get(id);
            if (cursor != null) {
                found.add(cursor);
            }
        }
        return found;
    }

    @Override
    public <S extends StravaActivitiesCursorEntity> S save(S entity) {
        cursors.put(entity.getAthleteId(), entity);
        return entity;
    }

    @Override
    public <S extends StravaActivitiesCursorEntity> List<S> saveAll(Iterable<S> entities) {
        List<S> saved = new ArrayList<>();
        for (S entity : entities) {
            save(entity);
            saved.add(entity);
        }
        return saved;
    }

    @Override
    public Optional<StravaActivitiesCursorEntity> findById(Long aLong) {
        return Optional.ofNullable(cursors.get(aLong));
    }

    @Override
    public boolean existsById(Long aLong) {
        return cursors.containsKey(aLong);
    }

    @Override
    public long count() {
        return cursors.size();
    }

    @Override
    public void deleteById(Long aLong) {
        cursors.remove(aLong);
    }

    @Override
    public void delete(StravaActivitiesCursorEntity entity) {
        cursors.remove(entity.getAthleteId());
    }

    @Override
    public void deleteAllById(Iterable<? extends Long> longs) {
        for (Long id : longs) {
            cursors.remove(id);
        }
    }

    @Override
    public void deleteAll(Iterable<? extends StravaActivitiesCursorEntity> entities) {
        for (StravaActivitiesCursorEntity entity : entities) {
            delete(entity);
        }
    }

    @Override
    public void deleteAll() {
        cursors.clear();
    }

    @Override
    public void flush() {
    }

    @Override
    public <S extends StravaActivitiesCursorEntity> S saveAndFlush(S entity) {
        return save(entity);
    }

    @Override
    public <S extends StravaActivitiesCursorEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
        return saveAll(entities);
    }

    @Override
    public void deleteAllInBatch(Iterable<StravaActivitiesCursorEntity> entities) {
        deleteAll(entities);
    }

    @Override
    public void deleteAllByIdInBatch(Iterable<Long> longs) {
        deleteAllById(longs);
    }

    @Override
    public void deleteAllInBatch() {
        deleteAll();
    }

    @Override
    public StravaActivitiesCursorEntity getOne(Long aLong) {
        return cursors.get(aLong);
    }

    @Override
    public StravaActivitiesCursorEntity getById(Long aLong) {
        return cursors.get(aLong);
    }

    @Override
    public StravaActivitiesCursorEntity getReferenceById(Long aLong) {
        return cursors.get(aLong);
    }

    @Override
    public Page<StravaActivitiesCursorEntity> findAll(Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<StravaActivitiesCursorEntity> findAll(Sort sort) {
        return findAll();
    }

    @Override
    public <S extends StravaActivitiesCursorEntity> Optional<S> findOne(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends StravaActivitiesCursorEntity> List<S> findAll(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends StravaActivitiesCursorEntity> List<S> findAll(Example<S> example, Sort sort) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends StravaActivitiesCursorEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends StravaActivitiesCursorEntity> long count(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends StravaActivitiesCursorEntity> boolean exists(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends StravaActivitiesCursorEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
        throw new UnsupportedOperationException();
    }
}
