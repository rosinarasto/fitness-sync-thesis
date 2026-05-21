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

final class ExecutionStats {

    private final int[] totalRequests = new int[RUNTIME_DAYS];
    private final int[] inactiveRequests = new int[RUNTIME_DAYS];
    private final int[] emptyPageDiscoveries = new int[RUNTIME_DAYS];
    private final int[] persistedOnlyDiscoveries = new int[RUNTIME_DAYS];
    private final int[] noActivityTodayChecks = new int[RUNTIME_DAYS];
    private final int[] futureActivityTodayChecks = new int[RUNTIME_DAYS];
    private final int[] rateLimitExceeded = new int[RUNTIME_DAYS];
    private final int[] incidentWindows = new int[RUNTIME_DAYS];
    private boolean incidentThisTick;

    void resetTick() {
        incidentThisTick = false;
    }

    void recordRequest(
            Instant now,
            boolean activeDataPresent,
            boolean emptyPage,
            boolean persistedOnly,
            boolean noActivityToday,
            boolean futureActivityToday
    ) {
        int dayIndex = dayIndex(now);
        totalRequests[dayIndex]++;
        if (!activeDataPresent) {
            inactiveRequests[dayIndex]++;
        }
        if (emptyPage) {
            emptyPageDiscoveries[dayIndex]++;
        }
        if (persistedOnly) {
            persistedOnlyDiscoveries[dayIndex]++;
        }
        if (noActivityToday) {
            noActivityTodayChecks[dayIndex]++;
        }
        if (futureActivityToday) {
            futureActivityTodayChecks[dayIndex]++;
        }
    }

    void recordRateLimitExceeded(Instant now) {
        int dayIndex = dayIndex(now);
        rateLimitExceeded[dayIndex]++;
        incidentThisTick = true;
    }

    void finishTick(Instant now) {
        if (incidentThisTick) {
            incidentWindows[dayIndex(now)]++;
        }
    }

    int totalRequests() {
        return sum(totalRequests);
    }

    int inactiveRequests() {
        return sum(inactiveRequests);
    }

    int emptyPageDiscoveries() {
        return sum(emptyPageDiscoveries);
    }

    int persistedOnlyDiscoveries() {
        return sum(persistedOnlyDiscoveries);
    }

    int noActivityTodayChecks() {
        return sum(noActivityTodayChecks);
    }

    int futureActivityTodayChecks() {
        return sum(futureActivityTodayChecks);
    }

    int rateLimitExceededCount() {
        return sum(rateLimitExceeded);
    }

    int rateLimitIncidentWindows() {
        return sum(incidentWindows);
    }

    int totalRequests(int dayIndex) {
        return totalRequests[dayIndex];
    }

    int inactiveRequests(int dayIndex) {
        return inactiveRequests[dayIndex];
    }

    int emptyPageDiscoveries(int dayIndex) {
        return emptyPageDiscoveries[dayIndex];
    }

    int persistedOnlyDiscoveries(int dayIndex) {
        return persistedOnlyDiscoveries[dayIndex];
    }

    int noActivityTodayChecks(int dayIndex) {
        return noActivityTodayChecks[dayIndex];
    }

    int futureActivityTodayChecks(int dayIndex) {
        return futureActivityTodayChecks[dayIndex];
    }

    int rateLimitExceededCount(int dayIndex) {
        return rateLimitExceeded[dayIndex];
    }

    int rateLimitIncidentWindows(int dayIndex) {
        return incidentWindows[dayIndex];
    }

    private int sum(int[] values) {
        int sum = 0;
        for (int value : values) {
            sum += value;
        }
        return sum;
    }

    private int dayIndex(Instant instant) {
        long dayIndex = Duration.between(SYNC_START_AT, instant).toDays();
        if (dayIndex < 0L) {
            return 0;
        }
        if (dayIndex >= RUNTIME_DAYS) {
            return RUNTIME_DAYS - 1;
        }
        return (int) dayIndex;
    }
}
