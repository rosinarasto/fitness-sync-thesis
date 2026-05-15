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

record SimulationOutcome(
        int totalRequests,
        int inactiveRequests,
        int emptyPageDiscoveries,
        int persistedOnlyDiscoveries,
        int noActivityTodayChecks,
        int futureActivityTodayChecks,
        int rateLimitExceededCount,
        int rateLimitIncidentWindows,
        int backlogEventsTotal,
        int backlogEventsSynced,
        double backlogEventCoveragePercent,
        int activityEventsTotal,
        int activityEventsSynced,
        double eventCoveragePercent,
        double averageActivitySyncDelayMinutes,
        double syncedWithin24hPercent,
        List<DailyMetrics> dailyMetrics
) {
    DailyMetrics day(int dayIndex) {
        return dailyMetrics.get(dayIndex);
    }
}
