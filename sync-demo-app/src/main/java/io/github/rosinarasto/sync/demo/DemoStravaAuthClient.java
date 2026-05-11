package io.github.rosinarasto.sync.demo;

import io.github.rosinarasto.sync.adapter.strava.client.StravaAuthClient;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaAthleteResponse;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaAuthTokenResponse;
import io.github.rosinarasto.sync.adapter.strava.model.response.StravaRefreshTokenResponse;
import org.springframework.stereotype.Component;

import java.time.Clock;

@Component
public class DemoStravaAuthClient implements StravaAuthClient {

    private final Clock clock;

    public DemoStravaAuthClient(Clock clock) {
        this.clock = clock;
    }

    @Override
    public StravaAuthTokenResponse exchangeAuthorizationCode(String code) {
        long athleteId = Long.parseLong(code.substring(code.lastIndexOf('-') + 1));
        return new StravaAuthTokenResponse(
                "demo-access-" + athleteId,
                "demo-refresh-" + athleteId,
                clock.instant().plusSeconds(3600).getEpochSecond(),
                new StravaAthleteResponse(athleteId, "Demo", "Athlete")
        );
    }

    @Override
    public StravaRefreshTokenResponse refreshToken(String refreshToken) {
        long athleteId = Long.parseLong(refreshToken.substring(refreshToken.lastIndexOf('-') + 1));
        return new StravaRefreshTokenResponse(
                "demo-access-" + athleteId,
                "demo-refresh-" + athleteId,
                clock.instant().plusSeconds(3600).getEpochSecond()
        );
    }
}

