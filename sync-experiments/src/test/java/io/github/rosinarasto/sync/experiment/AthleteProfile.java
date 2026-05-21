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

enum AthleteProfile {
    INACTIVE(0.30) {
        @Override
        int eventCountForDay(long athleteId, int dayIndex) {
            return 0;
        }
    },
    LOW(0.30) {
        @Override
        int eventCountForDay(long athleteId, int dayIndex) {
            return hitProbability(athleteId, dayIndex, 0.20) ? 1 : 0;
        }
    },
    MEDIUM(0.25) {
        @Override
        int eventCountForDay(long athleteId, int dayIndex) {
            return hitProbability(athleteId, dayIndex, 0.50) ? 1 : 0;
        }
    },
    HIGH(0.13) {
        @Override
        int eventCountForDay(long athleteId, int dayIndex) {
            return hitProbability(athleteId, dayIndex, 0.85) ? 1 : 0;
        }
    },
    ULTRA_HIGH(0.02) {
        @Override
        int eventCountForDay(long athleteId, int dayIndex) {
            return 2 + deterministicInt(athleteId, dayIndex, 17, 3);
        }
    };

    private final double populationShare;

    AthleteProfile(double populationShare) {
        this.populationShare = populationShare;
    }

    abstract int eventCountForDay(long athleteId, int dayIndex);

    double populationShare() {
        return populationShare;
    }

    static List<AthleteProfile> orderedProfiles() {
        return List.of(INACTIVE, LOW, MEDIUM, HIGH, ULTRA_HIGH);
    }

    static boolean hitProbability(long athleteId, int dayIndex, double probability) {
        return deterministicInt(athleteId, dayIndex, 11, 10_000) < (int) Math.round(probability * 10_000);
    }

    static int deterministicInt(long athleteId, int dayIndex, int salt, int boundExclusive) {
        long mixed = athleteId * 48_271L + dayIndex * 69_621L + salt * 1_048_573L;
        return (int) Math.floorMod(mixed ^ (mixed >>> 13), boundExclusive);
    }
}
