package io.github.rosinarasto.sync.adapter.strava.synctask.activities;

import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.model.StravaActivitiesCursorPhase;

import java.time.Instant;
import java.util.List;

/**
 * Small cursor-related helpers shared across activities sync steps.
 */
final class ActivitiesCursorState {

    private ActivitiesCursorState() {
    }

    static boolean cursorCompleted(StravaActivitiesCursorEntity cursor) {
        if (cursor.getPhase() == StravaActivitiesCursorPhase.LIST_IDS) {
            return false;
        }

        List<Long> pending = cursor.getPendingIds();
        if (pending == null) {
            return cursor.isLastPage();
        }

        return cursor.isLastPage() && cursor.getPendingIndex() >= pending.size();
    }

    static void updateMaxStartDate(StravaActivitiesCursorEntity cursor, Instant candidateStartDate) {
        if (candidateStartDate == null) {
            return;
        }

        if (cursor.getMaxStartDate() == null || candidateStartDate.isAfter(cursor.getMaxStartDate())) {
            cursor.setMaxStartDate(candidateStartDate);
        }
    }

    static boolean hasPendingIds(List<Long> pendingIds) {
        return pendingIds != null && !pendingIds.isEmpty();
    }
}
