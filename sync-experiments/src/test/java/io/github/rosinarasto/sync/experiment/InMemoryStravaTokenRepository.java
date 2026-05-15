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

final class InMemoryStravaTokenRepository implements StravaTokenRepository {

    private final Map<Long, StravaTokenEntity> tokens = new LinkedHashMap<>();

    InMemoryStravaTokenRepository(List<StravaTokenEntity> initialTokens) {
        for (StravaTokenEntity token : initialTokens) {
            tokens.put(token.getAthleteId(), token);
        }
    }

    @Override
    public List<StravaTokenEntity> findAll() {
        return new ArrayList<>(tokens.values());
    }

    @Override
    public List<StravaTokenEntity> findAllById(Iterable<Long> ids) {
        List<StravaTokenEntity> found = new ArrayList<>();
        for (Long id : ids) {
            StravaTokenEntity token = tokens.get(id);
            if (token != null) {
                found.add(token);
            }
        }
        return found;
    }

    @Override
    public <S extends StravaTokenEntity> S save(S entity) {
        tokens.put(entity.getAthleteId(), entity);
        return entity;
    }

    @Override
    public <S extends StravaTokenEntity> List<S> saveAll(Iterable<S> entities) {
        List<S> saved = new ArrayList<>();
        for (S entity : entities) {
            save(entity);
            saved.add(entity);
        }
        return saved;
    }

    @Override
    public Optional<StravaTokenEntity> findById(Long aLong) {
        return Optional.ofNullable(tokens.get(aLong));
    }

    @Override
    public boolean existsById(Long aLong) {
        return tokens.containsKey(aLong);
    }

    @Override
    public long count() {
        return tokens.size();
    }

    @Override
    public void deleteById(Long aLong) {
        tokens.remove(aLong);
    }

    @Override
    public void delete(StravaTokenEntity entity) {
        tokens.remove(entity.getAthleteId());
    }

    @Override
    public void deleteAllById(Iterable<? extends Long> longs) {
        for (Long id : longs) {
            tokens.remove(id);
        }
    }

    @Override
    public void deleteAll(Iterable<? extends StravaTokenEntity> entities) {
        for (StravaTokenEntity entity : entities) {
            delete(entity);
        }
    }

    @Override
    public void deleteAll() {
        tokens.clear();
    }

    @Override
    public void flush() {
    }

    @Override
    public <S extends StravaTokenEntity> S saveAndFlush(S entity) {
        return save(entity);
    }

    @Override
    public <S extends StravaTokenEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
        return saveAll(entities);
    }

    @Override
    public void deleteAllInBatch(Iterable<StravaTokenEntity> entities) {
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
    public StravaTokenEntity getOne(Long aLong) {
        return tokens.get(aLong);
    }

    @Override
    public StravaTokenEntity getById(Long aLong) {
        return tokens.get(aLong);
    }

    @Override
    public StravaTokenEntity getReferenceById(Long aLong) {
        return tokens.get(aLong);
    }

    @Override
    public Page<StravaTokenEntity> findAll(Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<StravaTokenEntity> findAll(Sort sort) {
        return findAll();
    }

    @Override
    public <S extends StravaTokenEntity> Optional<S> findOne(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends StravaTokenEntity> List<S> findAll(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends StravaTokenEntity> List<S> findAll(Example<S> example, Sort sort) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends StravaTokenEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends StravaTokenEntity> long count(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends StravaTokenEntity> boolean exists(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends StravaTokenEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
        throw new UnsupportedOperationException();
    }
}
