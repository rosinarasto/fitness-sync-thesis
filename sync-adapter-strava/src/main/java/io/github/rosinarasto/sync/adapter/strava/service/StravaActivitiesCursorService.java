package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorPhase;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaActivitiesCursorRepository;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Encapsulates lifecycle operations for {@link StravaActivitiesCursorEntity}.
 */
public class StravaActivitiesCursorService {

    private final StravaActivitiesCursorRepository repository;
    private final Clock clock;

    public StravaActivitiesCursorService(StravaActivitiesCursorRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public StravaActivitiesCursorEntity getOrCreate(Long athleteId, int days, boolean isUpdate) {
        return repository.findById(athleteId)
                .map(existing -> ensureCompatible(existing, days, isUpdate))
                .orElseGet(() -> repository.save(newCursor(athleteId, days, isUpdate)));
    }

    public StravaActivitiesCursorEntity save(StravaActivitiesCursorEntity cursor) {
        cursor.setUpdatedAt(clock.instant());
        return repository.save(cursor);
    }

    public void delete(Long athleteId) {
        repository.deleteById(athleteId);
    }

    public void deleteAll(Collection<Long> athleteIds) {
        repository.deleteAllByAthleteIdIn(athleteIds);
    }

    public StravaActivitiesCursorEntity reset(StravaActivitiesCursorEntity cursor, int days, boolean isUpdate) {
        Instant now = clock.instant();
        cursor.setDays(days);
        cursor.setUpdate(isUpdate);
        cursor.setPhase(StravaActivitiesCursorPhase.LIST_IDS);
        cursor.setNextPage(1);
        cursor.setPendingIds(List.of());
        cursor.setPendingIndex(0);
        cursor.setLastPage(false);
        cursor.setMaxStartDate(null);
        cursor.setUpdatedAt(now);
        return repository.save(cursor);
    }

    private StravaActivitiesCursorEntity ensureCompatible(StravaActivitiesCursorEntity cursor, int days, boolean isUpdate) {
        if (cursor.getDays() == days && cursor.isUpdate() == isUpdate) {
            return cursor;
        }
        return reset(cursor, days, isUpdate);
    }

    private StravaActivitiesCursorEntity newCursor(Long athleteId, int days, boolean isUpdate) {
        Instant now = clock.instant();
        StravaActivitiesCursorEntity cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(athleteId);
        cursor.setDays(days);
        cursor.setUpdate(isUpdate);
        cursor.setPhase(StravaActivitiesCursorPhase.LIST_IDS);
        cursor.setNextPage(1);
        cursor.setPendingIds(List.of());
        cursor.setPendingIndex(0);
        cursor.setLastPage(false);
        cursor.setMaxStartDate(null);
        cursor.setCreatedAt(now);
        cursor.setUpdatedAt(now);
        return cursor;
    }
}
