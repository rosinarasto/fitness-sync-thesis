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

enum ActivityPattern {
    UNIFORM_DAY("uniform_day") {
        @Override
        Instant availableAt(Instant dayStart, double ratio) {
            return dayStart.plus(scaleDuration(Duration.ofDays(1), ratio));
        }
    },
    MORNING_PEAK("morning_peak") {
        @Override
        Instant availableAt(Instant dayStart, double ratio) {
            if (ratio <= 0.7) {
                return dayStart.plus(Duration.ofHours(6)).plus(scaleDuration(Duration.ofHours(4), ratio / 0.7));
            }
            return dayStart.plus(Duration.ofHours(10)).plus(scaleDuration(Duration.ofHours(14), (ratio - 0.7) / 0.3));
        }
    },
    EVENING_PEAK("evening_peak") {
        @Override
        Instant availableAt(Instant dayStart, double ratio) {
            if (ratio <= 0.3) {
                return dayStart.plus(scaleDuration(Duration.ofHours(16), ratio / 0.3));
            }
            return dayStart.plus(Duration.ofHours(16)).plus(scaleDuration(Duration.ofHours(6), (ratio - 0.3) / 0.7));
        }
    },
    TWO_PEAKS("two_peaks") {
        @Override
        Instant availableAt(Instant dayStart, double ratio) {
            if (ratio <= 0.5) {
                return dayStart.plus(Duration.ofHours(6)).plus(scaleDuration(Duration.ofHours(4), ratio / 0.5));
            }
            return dayStart.plus(Duration.ofHours(17)).plus(scaleDuration(Duration.ofHours(4), (ratio - 0.5) / 0.5));
        }
    };

    private final String csvValue;

    ActivityPattern(String csvValue) {
        this.csvValue = csvValue;
    }

    abstract Instant availableAt(Instant dayStart, double ratio);

    String csvValue() {
        return csvValue;
    }

    static Duration scaleDuration(Duration duration, double ratio) {
        double clampedRatio = Math.max(0.0, Math.min(1.0, ratio));
        return Duration.ofSeconds((long) Math.floor(duration.getSeconds() * clampedRatio));
    }
}
