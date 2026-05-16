# fitness-sync experiments

Simulation experiments for evaluating `fitness-sync` synchronization behavior under Strava-style read rate limits.

The module depends on the real library modules:

- `sync-core`
- `sync-adapter-strava`

The experiment replaces only the external Strava boundary and persistence layer with deterministic in-memory implementations. The sync engine, scheduler, scoring, retry/backoff, deterministic initial jitter, rate-limit budgeting, activities cursor flow, and adapter sync task code paths come from the library modules.

## Run

From the repository root:

```bash
./gradlew --no-daemon --console=plain :sync-experiments:test --tests io.github.rosinarasto.sync.experiment.SyncScalabilityExperimentTest --rerun-tasks
```

The test prints CSV-like daily metrics to the Gradle test output. The summarized values are documented in:

```text
docs/experiments/sync-scalability-report.md
```

## Structure

- `SyncScalabilityExperimentTest` defines the evaluated scenarios and prints raw daily metrics.
- `ExperimentConfig` contains shared simulation constants.
- `ActivityPattern`, `AthleteProfile`, `AthletePopulation`, and `ActivityEvent` define the generated activity population.
- `FakeStravaApiClient`, `FakeStravaAuthClient`, and `FakeStravaDataSink` simulate the external Strava boundary and host application sink.
- `InMemory*Repository` classes provide deterministic in-memory repository implementations for the experiment.
- `ExecutionStats` and `SimulationOutcome` collect and expose metrics used by the report.

## Notes

- The experiment is deterministic and uses fixed input profiles.
- It is not part of the adapter unit test suite; it is a reproducible simulation workload.
- The report tables aggregate days `1-13`; day `14` is excluded to avoid end-of-window bias.
