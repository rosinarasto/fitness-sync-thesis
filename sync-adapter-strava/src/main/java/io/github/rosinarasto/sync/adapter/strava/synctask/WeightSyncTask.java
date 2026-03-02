package io.github.rosinarasto.sync.adapter.strava.synctask;

import io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import io.github.rosinarasto.sync.adapter.strava.service.StravaAthleteService;
import io.github.rosinarasto.sync.adapter.strava.service.TokenManagementService;
import io.github.rosinarasto.sync.core.api.SyncTask;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Synchronization task for weight sync.
 */
@Component
public class WeightSyncTask implements SyncTask {

    private final Logger logger = LoggerFactory.getLogger(WeightSyncTask.class);

    private final StravaAthleteService stravaAthleteService;
    private final TokenManagementService tokenManagementService;

    private final StravaDataSink stravaDataSink;

    private final StravaTokenRepository stravaTokenRepository;

    public WeightSyncTask(
            TokenManagementService tokenManagementService,
            StravaAthleteService stravaAthleteService,
            StravaDataSink stravaDataSink,
            StravaTokenRepository stravaTokenRepository
    ) {
        this.tokenManagementService = tokenManagementService;
        this.stravaAthleteService = stravaAthleteService;
        this.stravaDataSink = stravaDataSink;
        this.stravaTokenRepository = stravaTokenRepository;
    }

    @Override
    public SyncTaskType getTaskType() {
        return SyncTaskType.WEIGHT;
    }

    /**
     * Executes a weight sync for the given athlete:
     * <ol>
     *     <li>ensures the Strava token is valid</li>
     *     <li>fetches current weight from Strava</li>
     *     <li>persists the weight via {@link StravaDataSink}</li>
     * </ol>
     *
     * @param subjectId athlete/subject id
     */
    @Override
    public void execute(String subjectId) {
        var token = stravaTokenRepository.findById(subjectId).orElseThrow();
        tokenManagementService.ensureValidToken(token);

        var athleteWeight = stravaAthleteService.fetchAthleteWeight(token);
        stravaDataSink.persistWeight(athleteWeight);

        logger.info("Finished refreshing athlete's weight {}, weight: {}.", token.getAthleteId(), athleteWeight.weight());
    }
}
