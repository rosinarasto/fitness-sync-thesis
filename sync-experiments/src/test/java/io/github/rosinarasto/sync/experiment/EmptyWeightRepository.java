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

final class EmptyWeightRepository implements WeightSyncTaskStatusRepository {

    @Override
    public List<WeightSyncTaskStatusEntity> findAllNonBlockedBoosted() {
        return List.of();
    }

    @Override
    public Optional<WeightSyncTaskStatusEntity> findByAthleteId(Long athleteId) {
        return Optional.empty();
    }

    @Override
    public <S extends WeightSyncTaskStatusEntity> S save(S entity) {
        return entity;
    }

    @Override
    public List<WeightSyncTaskStatusEntity> findAll() {
        return List.of();
    }

    @Override
    public List<WeightSyncTaskStatusEntity> findAllById(Iterable<SyncTaskStatusId> ids) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void flush() {
    }

    @Override
    public <S extends WeightSyncTaskStatusEntity> S saveAndFlush(S entity) {
        return entity;
    }

    @Override
    public <S extends WeightSyncTaskStatusEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
        return List.of();
    }

    @Override
    public void deleteAllInBatch(Iterable<WeightSyncTaskStatusEntity> entities) {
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
    public WeightSyncTaskStatusEntity getOne(SyncTaskStatusId syncTaskStatusId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public WeightSyncTaskStatusEntity getById(SyncTaskStatusId syncTaskStatusId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public WeightSyncTaskStatusEntity getReferenceById(SyncTaskStatusId syncTaskStatusId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends WeightSyncTaskStatusEntity> List<S> saveAll(Iterable<S> entities) {
        return List.of();
    }

    @Override
    public Optional<WeightSyncTaskStatusEntity> findById(SyncTaskStatusId syncTaskStatusId) {
        return Optional.empty();
    }

    @Override
    public boolean existsById(SyncTaskStatusId syncTaskStatusId) {
        return false;
    }

    @Override
    public long count() {
        return 0L;
    }

    @Override
    public void deleteById(SyncTaskStatusId syncTaskStatusId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void delete(WeightSyncTaskStatusEntity entity) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void deleteAllById(Iterable<? extends SyncTaskStatusId> ids) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void deleteAll(Iterable<? extends WeightSyncTaskStatusEntity> entities) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void deleteAll() {
        throw new UnsupportedOperationException();
    }

    @Override
    public Page<WeightSyncTaskStatusEntity> findAll(Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<WeightSyncTaskStatusEntity> findAll(Sort sort) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends WeightSyncTaskStatusEntity> Optional<S> findOne(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends WeightSyncTaskStatusEntity> List<S> findAll(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends WeightSyncTaskStatusEntity> List<S> findAll(Example<S> example, Sort sort) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends WeightSyncTaskStatusEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends WeightSyncTaskStatusEntity> long count(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends WeightSyncTaskStatusEntity> boolean exists(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends WeightSyncTaskStatusEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
        throw new UnsupportedOperationException();
    }
}
