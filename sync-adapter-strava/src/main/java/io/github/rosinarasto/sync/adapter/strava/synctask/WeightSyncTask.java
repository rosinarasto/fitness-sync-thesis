package io.github.rosinarasto.sync.adapter.strava.synctask;

import io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import io.github.rosinarasto.sync.adapter.strava.service.StravaAthleteService;
import io.github.rosinarasto.sync.adapter.strava.service.TokenManagementService;
import io.github.rosinarasto.sync.core.api.SyncTask;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Synchronization task for weight sync.
 */
public class WeightSyncTask implements SyncTask {

    private static final Logger log = LoggerFactory.getLogger(WeightSyncTask.class);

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
     * @param athleteId athlete id
     */
    @Override
    public void execute(Long athleteId) {
        var token = stravaTokenRepository.findById(athleteId)
                .orElseThrow(() -> new IllegalStateException("No Strava token found for athleteId=" + athleteId));
        tokenManagementService.ensureValidToken(token);

        var athleteWeight = stravaAthleteService.fetchAthleteWeight(token);
        stravaDataSink.persistWeight(athleteWeight);

        log.info("Finished refreshing athlete's weight {}, weight: {}.", athleteId, athleteWeight.weight());
    }
}
