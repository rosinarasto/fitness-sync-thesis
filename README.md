# fitness-sync

Library (Spring Boot *starter-style*) for synchronizing fitness data with a focus on **bounded / incremental sync**.

## Repository structure

This repository contains the library modules, a runnable demo application, and experiment artifacts used to evaluate synchronization behavior.

- **`sync-core`** contains the generic synchronization core.
- **`sync-adapter-strava`** contains the Strava-specific adapter.
- **`sync-demo-app`** contains a runnable demonstration application with Docker support.
- **`docs/experiments`** contains the synchronization experiment report.
- **`sync-adapter-strava/src/test/java/io/github/rosinarasto/sync/experiment`** contains the simulation experiment test.

The main library implementation is contained in `sync-core` and `sync-adapter-strava`. The demo and experiment parts are included for illustration and reproducibility.

## Runnable backend demo

For a real Spring Boot application that embeds `sync-core` and `sync-adapter-strava`, use one of these commands from the repository root.

The easiest option for reviewers who do not have Java/Gradle configured locally is Docker:

```bash
./run-demo-docker.sh
```

On Windows:

```bat
run-demo-docker.bat
```

If Java 17+ is available locally, the Gradle wrapper can be used instead:

```bash
./run-demo.sh
```

or directly:

```bash
./gradlew :sync-demo-app:run
```

Then open:

- UI: `http://localhost:8080`

No local Gradle installation is required. The Gradle wrapper is part of the repository. The Docker path does not require local Java either.

The demo app uses an in-memory H2 database and seeded demo athletes. It executes the real `SyncEngine`,
`SyncOrchestrator`, `SyncExecutor`, Strava adapter `SyncTask` implementations, token lookup, activity cursor lifecycle,
and `StravaDataSink` boundary. Only the external Strava HTTP clients use demo implementations, so the demo can run offline without real
OAuth credentials.

See [`sync-demo-app/README.md`](sync-demo-app/README.md) for the full demo walkthrough and scenarios.

## License

Licensed under the MIT License. See the [LICENSE](LICENSE) file.

This repository is split into:

- **`sync-core`** – generic sync engine (candidate selection, scoring, retry/backoff, rate-limit-aware scheduling, persisted task statuses)
- **`sync-adapter-strava`** – Strava integration (OAuth, HTTP clients, DTO mapping, JPA entities for tokens & cursors, `SyncTask` implementations)

> The library modules are meant to be **embedded** into an existing Spring Boot application which provides a database
> (JPA) and a “data sink” implementation (where activities/weight should be stored). The `sync-demo-app` module is only
> a runnable consumer application for demonstration purposes.

---

## Architecture

### Modules and responsibilities

```text
fitness-sync
├─ sync-core
│  ├─ SyncEngine (tick)
│  ├─ SyncOrchestrator (candidate selection)
│  ├─ SyncExecutor (execute + update status)
│  ├─ JPA: sync_task_status (SINGLE_TABLE inheritance) + repositories
│  ├─ RetryPolicy + BackoffPolicy
│  └─ RateLimitService (budget per tick)
└─ sync-adapter-strava
   ├─ StravaOAuthService (authorization_code -> tokens)
   ├─ StravaApiClient + StravaAuthClient (HTTP)
   ├─ SyncTask: ActivitiesSyncTask, WeightSyncTask
   ├─ Cursor: strava_activities_cursor (+ pending ids)
   ├─ Public API: ActivitiesSyncRequestService, WeightSyncRequestService
   └─ StravaDataSink (SPI implemented by the embedding app)
```

### Spring Boot auto-configuration

- `sync-core` auto-config: `SyncCoreAutoConfig` → `SyncCoreBeansConfiguration`
- `sync-adapter-strava` auto-config: `SyncAdapterStravaAutoConfig` → `SyncAdapterStravaBeansConfiguration`

Both modules use **explicit bean registration** (no broad component scanning) to reduce collisions with application-wide beans.

For the Strava adapter, higher-level Strava beans are only created when the required OAuth properties are present:

- `sync.adapter.strava.enabled=true` (default)
- `strava.clientId`
- `strava.clientSecret`

This is enforced via conditional Strava auto-configuration, which helps avoid half-configured adapter beans in applications
that include the module but do not want to activate Strava integration yet. The adapter is activated only when:

- `sync.adapter.strava.enabled` is not set to `false`
- `strava.clientId` is present and non-blank
- `strava.clientSecret` is present and non-blank

If you want to keep the library on the classpath but explicitly disable Strava integration, set:

```properties
sync.adapter.strava.enabled=false
```

In that mode the application can still start, but Strava-specific beans and synchronization tasks will not be registered.

---

## Synchronization algorithm (high-level)

### 1) Tick

The entry point is `SyncEngine.tick()` or `SyncEngine.tick(Duration tickInterval)`.

```text
tick()
  -> orchestrator.computeCandidates(tickInterval)
  -> for each candidate: executor.execute(candidate)
```

The no-arg `tick()` variant uses a default interval of **60 seconds**.

`tickInterval` is the expected time between ticks (e.g. 1s, 10s, 1min) and is used for:

- validation (`TickIntervalValidator`)
- rate-limit budgeting (how many tasks should be allowed per tick)
- scoring (defining what is “stale” / “too recent”)

#### Duration-based scoring thresholds

Scoring thresholds are expressed as **durations** (wall-clock time), independent of the engine tick interval.

Spring Boot accepts both ISO-8601 (`PT24H`) and simplified units (`24h`, `60m`, ...).

### 2) Candidate selection (orchestration)

`SyncOrchestrator.computeCandidates(...)`:

1. loads all non-blocked tasks (`SyncTaskStatusService.getAllNonBlockedTasks()`)
2. computes a **score** for each status (`SyncScoringService.score(status)`)
3. sorts by score (descending)
4. applies a limit from `RateLimitService.allowedFor(tickInterval)`
5. returns `List<SyncCandidate(taskType, athleteId)>`

Scoring is intentionally fixed and configuration-driven. Recent-attempt fairness is controlled by
`recentAttemptThreshold` and `recentAttemptPenalty`, while inactive athletes are filtered naturally
through adapter-managed `blockedUntil` cooldowns.

### 3) Executing a candidate (retry/backoff + status)

`SyncExecutor.execute(candidate)`:

- finds a `SyncTask` implementation by `taskType` (via `SyncTaskRegistry`)
- loads the persisted status (via `SyncTaskStatusHandler`)
- sets `lastAttemptAt`
- calls `task.execute(athleteId)`

On success:

- generic success reset sets `taskState=ACTIVE`, `blockedUntil=null`, `lastSuccessAt=now`, `consecutiveFailures=0`, `lastError=null`
- task-specific success hooks may then apply additional state (for example weight sync clears its boost after success, while activities sync clears boost/overrides only when the full cursor flow is completed)

On failure:

- `consecutiveFailures++`
- `lastError` = stack trace (truncated)
- if `RetryPolicy.shouldRetry(e)` → set `blockedUntil = now + BackoffPolicy.nextDelay(...)`
- else set `taskState=PERMANENTLY_FAILED`

**RetryPolicy** treats these exceptions as retryable:

- `TransientApiException` (I/O, 5xx, unknown status, ...)
- `RateLimitExceededException` (429)

`UnauthorizedException` (401/403) is intentionally **not** retried automatically. In practice these failures often require
manual intervention (for example re-authorizing the athlete or fixing credentials), so the task is marked as
`PERMANENTLY_FAILED` instead of being repeatedly rescheduled.

### 4) Discovery cooldown for inactive athletes

The Strava activities adapter keeps lightweight discovery metadata in `ActivitiesSyncTaskStatusEntity`:

- `lastDiscoveryAt`
- `consecutiveEmptyDiscoveries`

When a terminal `LIST_IDS` pass finishes without any pending activity IDs, the adapter treats that as a
successful but empty discovery. In that case it increases the empty-discovery counter and requests a cooldown
that is restored after the generic success reset:

- first empty discovery: `6h`
- second consecutive empty discovery: `24h`
- third and later consecutive empty discoveries: `72h`

When discovery finds pending IDs again, the empty-discovery counter is reset and the athlete becomes eligible
for regular scheduling immediately. Manual refresh requests also reset this inactivity backoff.

**BackoffPolicy** is exponential (hours) capped at 24h: 1h, 2h, 4h, ... max 24h.

---

## Strava adapter – incremental sync and cursor

### Activities sync as a state machine

Activities sync is designed so that *one task execution does at most 1 HTTP request*, keeping runtime bounded.

`ActivitiesSyncTask.execute(athleteId)`:

1. loads `StravaTokenEntity` from DB and refreshes it if expired (`TokenManagementService.ensureValidToken`)
2. determines sync parameters (`lookBackWindow`, `isUpdate`) from status overrides or `ActivitiesSyncSettings` defaults
3. gets/creates a per-athlete cursor `StravaActivitiesCursorEntity` (`StravaActivitiesCursorService`)
4. executes **one step** via `ActivitiesSyncRunner.runOneStep(...)`

Cursor phases (`StravaActivitiesCursorPhase`):
- `LIST_IDS` – calls Strava API to fetch one page of activity stubs, deduplicates IDs, and on refresh runs filters out activities that already exist locally
- `FETCH_DETAILS` – iterates through pending IDs and fetches one activity detail per tick, passing it to `StravaDataSink.persistActivity(...)`

`StravaDataSink.persistActivity(...)` is part of the embedding application's SPI boundary. Its implementation should be
transactional/atomic (`@Transactional`, `TransactionTemplate`, or equivalent) so a failed write does not leave partial
data behind. If persistence fails, the method should throw an exception and the current sync step is considered failed,
so the normal retry/backoff logic can handle it.

For refresh runs, the adapter also calls `StravaDataSink.findExistingActivityIds(...)` to avoid fetching details for
activities that are already persisted locally. Update runs intentionally skip this optimization and reprocess all
activities in the current look-back window.

When the cursor is completed:

- status is updated with `fetchedUntil = cursor.maxStartDate`
- cursor is deleted (`cursorService.delete(athleteId)`) so the next run starts with a fresh cursor/window

### Weight sync

`WeightSyncTask`:

1. validates/refreshes the token
2. fetches athlete profile (currently only weight) via `StravaAthleteService.fetchAthleteWeight(...)`
3. persists it via `StravaDataSink.persistWeight(...)`

If a Strava token refresh succeeds at the HTTP level but returns incomplete token data, the adapter fails the current
execution immediately instead of continuing with a partially populated token entity. This avoids follow-up requests
being sent with invalid credentials and lets the normal retry/backoff flow handle the transient failure explicitly.

Note: in `sync-core`, weight sync is currently scheduled primarily via **manual boost** (repository query filters `priorityBoost > 0`).

---

## Data flows

### OAuth (authorization code exchange)

1. The application receives `code` from the Strava OAuth redirect.
2. It calls `StravaOAuthService.exchangeAuthorizationCode(code)`.
3. The adapter:
   - calls Strava `/oauth/token` via `StravaAuthClient.exchangeAuthorizationCode(...)`
   - stores `StravaTokenEntity(athleteId, accessToken, refreshToken, accessExpiration)` in DB (`strava_token`)
4. The application typically then calls `SyncInitService.initSyncTaskStatuses(athleteId)` to create records in `sync_task_status`.

### Activities (incremental)

```text
tick
 -> SyncOrchestrator
 -> SyncExecutor
 -> ActivitiesSyncTask
    -> TokenManagementService (refresh if needed)
    -> StravaActivitiesCursorService (getOrCreate)
    -> ActivitiesSyncRunner
       (LIST_IDS) -> StravaActivitiesService.getActivityIds -> StravaApiClient.getActivitiesForAthlete
       (DETAIL)   -> StravaActivitiesService.fetchActivity  -> StravaApiClient.fetchActivity
       -> StravaDataSink.persistActivity (implemented by the app)
```

For idempotency, the embedding application should treat `StravaActivityDto.stravaId` as the stable external identifier
of the Strava activity and use it as a unique key when persisting data. This prevents duplicates if the same activity
is fetched again after a retry, restart, or partial sync progress.

The default activities window is a duration-based `lookBackWindow` (default `P15D`). For refresh runs the adapter uses:

- `after = fetchedUntil - lookBackWindow`
- `before = now`

For update runs the adapter uses:

- `after = now - lookBackWindow`
- `before = now`

### Rate limit snapshots

After every Strava API call, `StravaApiClient`:

- parses rate-limit headers (`RateLimitParser`)
- publishes them to `RateLimitService.update(snapshot)`

Then `sync-core` uses `RateLimitService.allowedFor(tickInterval)` to compute how many tasks can run per tick.

To avoid planning work right up to the reported quota edge, `sync-core` also applies a configurable
rate-limit safety buffer before computing the per-tick budget:

- `sync.rate-limit.safety-buffer=3` by default
- the buffer is subtracted from both short-window and long-window remaining quota
- set it to `0` if you want to fully consume the reported remaining quota

---

## Limitations and assumptions

- This is a library. The embedding application must:
  - use Spring Boot + Spring Data JPA
  - configure a datasource (DB) and entity scanning
  - provide an implementation of `StravaDataSink`
  - run `SyncEngine.tick(...)` periodically (scheduler)
- Strava API has rate limits — the engine adapts via snapshots, but:
  - the first run without a snapshot uses a default fallback window (100 / 15min, 1000 / day)
  - HTTP 429 results in `RateLimitExceededException` → retry with backoff
- `ActivitiesSyncRunner` does max 1 HTTP call per step; end-to-end completion depends on the number of activities (spread across ticks).
- `WeightSyncTask` is currently scheduled only when manually boosted (`priorityBoost > 0`).

---

## How to run / use

### Build and tests

```bash
./gradlew build
./gradlew test
```

### Using it from a Spring Boot application

1) Add dependencies (publishing is configured to a local Gradle build repo for testing, or include as a multi-module/composite build):

```kotlin
dependencies {
  implementation("io.github.rosinarasto:sync-core:<version>")
  implementation("io.github.rosinarasto:sync-adapter-strava:<version>")
}
```

2) Configure required properties (at minimum OAuth):

```properties
sync.adapter.strava.enabled=true # optional, defaults to true

strava.clientId=...      # required
strava.clientSecret=...  # required

# sync-core scoring tuning
sync.scoring.baseScore=100
sync.scoring.failurePenalty=5
sync.scoring.priorityBoostMultiplier=10
sync.scoring.staleSuccessStep=8h
sync.scoring.staleSuccessCap=72h
sync.scoring.staleSuccessRewardPerStep=2
sync.scoring.recentAttemptThreshold=1h
sync.scoring.recentAttemptPenalty=5

# sync-core rate-limit tuning
sync.rate-limit.safety-buffer=3
```

Internally, the library now binds configuration through dedicated Spring Boot
`@ConfigurationProperties` types:

- `StravaClientProperties` → `strava.clientId`, `strava.clientSecret`
- `StravaFeatureProperties` → `sync.adapter.strava.*`
- `SyncScoringProperties` → `sync.scoring.*`
- `RateLimitProperties` → `sync.rate-limit.*`

That means the public property names stay the same, but the configuration wiring inside the
library is now centralized and more consistent. The Strava token endpoint URL is kept internally
in `StravaAuthClient` as a stable adapter default.

For activities listing, the adapter uses Strava's maximum page size (`per_page=200`) internally.
That value is intentionally hardcoded so pagination remains correct and consistent across deployments.

3) Implement `StravaDataSink` (where the synchronized data should be written):

```java
@Component
class MyStravaDataSink implements StravaDataSink {
  @Override
  public java.util.Set<Long> findExistingActivityIds(Long athleteId, java.util.Collection<Long> stravaActivityIds) {
    // return already persisted Strava activity IDs for this athlete
    return java.util.Set.of();
  }

  @Override
  public void persistActivity(Long athleteId, StravaActivityDto activity, boolean isUpdate) {
    // write to your DB using activity.stravaId() as unique external key / upsert key
  }

  @Override
  public void persistWeight(StravaAthleteWeightDto weight) {
    // write to your DB
  }
}
```

4) After an athlete connects via OAuth:

- call `StravaOAuthService.exchangeAuthorizationCode(code)`
- then `SyncInitService.initSyncTaskStatuses(athleteId)`

5) Schedule periodic ticks (example: every 60 seconds):

```java
@Component
class SyncScheduler {
  private final SyncEngine syncEngine;

  SyncScheduler(SyncEngine syncEngine) { this.syncEngine = syncEngine; }

  @Scheduled(fixedDelayString = "PT60S")
  void tick() {
    syncEngine.tick();
  }
}

// Alternative with an explicit custom interval (every 10 seconds):
// @Scheduled(fixedDelayString = "PT10S")
// void tick() {
//   syncEngine.tick(java.time.Duration.ofSeconds(10));
// }
```

### Manually triggering sync

- activities: `ActivitiesSyncRequestService.refreshActivities(lookBackWindow, isUpdate)` or `refreshAthleteActivities(...)`
- weight: `WeightSyncRequestService.refreshWeights()` or `refreshAthleteWeight(...)`

These API methods increase `priorityBoost` on task statuses and (for activities) reset/delete the cursor so the sync restarts with the new parameters.

---

## Notes

- `sync-core` keeps its settings as plain types and provides defaults via Spring beans, so applications can override them as needed.
