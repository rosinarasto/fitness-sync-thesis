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

final class ActivityEvent {

    private final long eventId;
    private final long athleteId;
    private final int populationDayIndex;
    private final Instant availableAt;
    private Instant syncedAt;

    ActivityEvent(long eventId, long athleteId, int populationDayIndex, Instant availableAt) {
        this.eventId = eventId;
        this.athleteId = athleteId;
        this.populationDayIndex = populationDayIndex;
        this.availableAt = availableAt;
    }

    long eventId() {
        return eventId;
    }

    long athleteId() {
        return athleteId;
    }

    int populationDayIndex() {
        return populationDayIndex;
    }

    Instant availableAt() {
        return availableAt;
    }

    boolean isBacklogEvent() {
        return availableAt.isBefore(SYNC_START_AT);
    }

    OptionalInt runtimeDayIndex() {
        if (availableAt.isBefore(SYNC_START_AT)) {
            return OptionalInt.empty();
        }

        Instant runtimeEnd = SYNC_START_AT.plus(EXPERIMENT_DURATION);
        if (!availableAt.isBefore(runtimeEnd)) {
            return OptionalInt.empty();
        }

        return OptionalInt.of((int) Duration.between(SYNC_START_AT, availableAt).toDays());
    }

    Instant syncedAt() {
        return syncedAt;
    }

    boolean isSynced() {
        return syncedAt != null;
    }

    void markSynced(Instant syncedAt) {
        this.syncedAt = syncedAt;
    }
}
