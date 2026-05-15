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

final class FakeStravaAuthClient implements StravaAuthClient {

    private final Clock clock;

    FakeStravaAuthClient(Clock clock) {
        this.clock = clock;
    }

    @Override
    public StravaAuthTokenResponse exchangeAuthorizationCode(String code) {
        long athleteId = Long.parseLong(code);
        return new StravaAuthTokenResponse(
                "token-" + athleteId,
                "refresh-" + athleteId,
                clock.instant().plus(Duration.ofDays(365)).getEpochSecond(),
                new StravaAthleteResponse(athleteId, "Test", "Athlete")
        );
    }

    @Override
    public StravaRefreshTokenResponse refreshToken(String refreshToken) {
        String suffix = refreshToken.substring(refreshToken.indexOf('-') + 1);
        return new StravaRefreshTokenResponse(
                "token-" + suffix,
                "refresh-" + suffix,
                clock.instant().plus(Duration.ofDays(365)).getEpochSecond()
        );
    }
}
