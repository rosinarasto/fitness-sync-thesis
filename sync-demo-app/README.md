# fitness-sync demo app

Runnable Spring Boot application for demonstrating `fitness-sync`.

The demo embeds the real library modules:

- `sync-core`
- `sync-adapter-strava`

The external Strava boundary and host-application sink storage are replaced by demo implementations so the app can run offline without OAuth credentials or real Strava HTTP calls.
All athletes, activities, weights, tokens, and upstream responses are seeded demo data. No real Strava account or real user data is used.

## Run

From the repository root, the most environment-independent option is Docker:

```bash
./run-demo-docker.sh
```

This path does not require local Java or Gradle. Docker builds the demo with JDK 17 inside the container.

If Java 17+ is available locally, run the Gradle-wrapper based script:

```bash
./run-demo.sh
```

Equivalent direct commands are also available when the shell scripts are not suitable.

Direct Gradle command on Linux/macOS:

```bash
./gradlew :sync-demo-app:run
```

Direct Gradle command on Windows:

```bat
gradlew.bat --no-daemon --console=plain :sync-demo-app:run -PdemoPort=8080
```

Direct Docker commands on any platform:

```bash
docker build -f sync-demo-app/Dockerfile -t fitness-sync-demo .
docker run --rm -p 8080:8080 fitness-sync-demo
```

Then open:

```text
http://localhost:8080
```

If port `8080` is already used, choose another host port:

```bash
DEMO_PORT=8081 ./run-demo-docker.sh
```

or, for local Java:

```bash
DEMO_PORT=8081 ./run-demo.sh
```

With direct Docker commands, pass the desired host port to `docker run`:

```bash
docker run --rm -p 8081:8080 fitness-sync-demo
```

With direct Gradle commands, pass `demoPort`:

On Linux/macOS:

```bash
./gradlew --no-daemon --console=plain :sync-demo-app:run -PdemoPort=8081
```

On Windows:

```bat
gradlew.bat --no-daemon --console=plain :sync-demo-app:run -PdemoPort=8081
```

The UI is the intended entry point for exploring the demo. The REST API is used by the UI internally. The database is in-memory and is seeded on startup.

### Runtime Requirements

Use one of these options:

- Docker Desktop or Docker Engine, no local Java/Gradle needed
- Java 17 or newer, no local Gradle needed because the repository includes `gradlew`

The demo does not require Strava OAuth credentials, a local database, or any custom environment variables.

## What Is Real

The demo uses the real:

- `SyncEngine.tick(...)`
- `SyncOrchestrator` candidate selection
- `SyncExecutor` success/failure handling
- scoring service
- retry/backoff policies
- rate-limit budget service
- JPA `sync_task_status` entities and repositories
- Strava adapter activities and weight `SyncTask` implementations
- Strava token lookup/refresh orchestration
- Strava activities cursor state machine
- `StravaDataSink` SPI boundary

The app provides demo implementations for:

- `StravaApiClient`
- `StravaAuthClient`
- `StravaDataSink`

That means scheduling, scoring, cursor progress, retry/backoff handling, and task-status persistence use the same library code paths as a real embedding application. The simulated parts are the external Strava service and the application-specific sink storage.

## Seeded Data

On reset/startup, the demo creates:

- four athletes
- Strava tokens for each athlete
- one `ACTIVITIES` and one `WEIGHT` task status per athlete
- initial manual boosts for selected tasks
- one pre-existing activities cursor in `FETCH_DETAILS`
- an empty persisted sink table for demo activities/weights

The demo persists data into these in-memory tables:

- `sync_task_status`
- `strava_token`
- `strava_activities_cursor`
- `strava_activities_cursor_pending_ids`
- `demo_athlete`
- `demo_activity`
- `demo_weight`
- `demo_sync_event`

## UI Sections

### Athlete Requests

Shows seeded athletes and current demo upstream state.

Each athlete card exposes only the user-facing flow:

- `Request weight`

`Request weight` calls the real adapter `WeightSyncRequestService`. It represents an athlete asking the
application to refresh current weight data.

### Admin Task Controls

Shows persisted core `sync_task_status` rows and exposes task-specific admin actions.

Important columns:

- `Pool`: whether this row is currently eligible for scoring/candidate selection
- `Score`: score from the real `SyncScoringService`
- `Override days`: temporary look-back override for an activities sync request
- `Update`: whether already-known activities should be reprocessed
- `Failures`: consecutive retryable failures
- `Blocked until`: retry/backoff or discovery cooldown
- `Last attempt` and `Last success`: backend tie-breakers used when rows have the same score
- `Cursor`: activities cursor phase and remaining pending details

For `WEIGHT`, only rows with `priority_boost > 0` enter the scoring pool.
Rows in the scoring pool are ordered like the backend candidate selection: score descending, then older
`lastAttemptAt`, then older `lastSuccessAt`, then athlete id.

Each row has task-specific scheduling actions:

- `Sync activities`: calls the real adapter `ActivitiesSyncRequestService` for that athlete and uses the row's
  `Override days` and `Update` values
- `Sync weight`: calls the real adapter `WeightSyncRequestService`
- `Fail next`: arms one controlled retryable failure for the selected athlete/task

### Activity Cursor Table

Shows the Strava activities cursor table.

Activities sync is bounded:

- `LIST_IDS` performs one list-page request
- `FETCH_DETAILS` fetches one activity detail per task execution

This makes long activity backlogs visible without one tick doing unbounded work.

### Persisted Sink Data

Shows records written through the demo `StravaDataSink`.

These rows show that the real adapter task reached the application sink boundary:

- activities from `persistActivity(...)`
- weights from `persistWeight(...)`

### Rate-limit Snapshot

Shows the current demo rate-limit budget consumed by Strava client calls.

`Run tick` uses the real rate-limit-aware planner. The default tick button calls `SyncEngine.tick()` with the core default interval of 1 minute.

### Event Stream

Shows a readable trace of important operations:

- demo Strava list/detail/weight calls
- manual sync requests
- armed failures
- retries/backoff
- reset events

## Demo Scenarios

### 1. Normal Scheduling

Click `Run tick`.

Expected behavior:

- the real `SyncEngine` computes candidates
- zero or more eligible tasks execute according to the current rate-limit budget
- if a task is selected, activity cursor or sink rows change
- event stream records what happened

### 2. User Weight Request

Click `Request weight` on a specific athlete card.

Expected behavior:

- the real adapter request service increases priority for that athlete's `WEIGHT` task
- the weight row enters the scoring pool
- a later tick can execute the real weight sync task and persist a weight row

### 3. Admin Manual Activities Sync

Set `Override days` and `Update` on a specific athlete's `ACTIVITIES` row, then click `Sync activities`.

Expected behavior:

- the real adapter request service clears the athlete's activities cursor
- the activities row receives a manual priority boost
- the override look-back window is set from that row's `Override days` input
- when `Update` is enabled, already-known activities are reprocessed instead of filtered out

### 4. Admin Weight Sync

Click `Sync weight` on a specific athlete's `WEIGHT` row.

Expected behavior:

- the real adapter request service increases priority for that athlete's `WEIGHT` task
- a later tick can re-run current weight synchronization

### 5. Bounded Activities Cursor

Run ticks repeatedly while an activities cursor is in `FETCH_DETAILS`.

Expected behavior:

- each selected execution of that activities task fetches at most one pending activity detail
- `pendingIndex` increases
- `pendingRemaining` decreases
- `priority_boost` decreases by 1 after each fetched detail
- when the cursor completes, it is deleted and core clears the remaining boost/overrides

### 6. Retry/Backoff

Click `Fail next` on a specific task row, then run a tick that selects that athlete/task.

Expected behavior:

- the demo Strava client throws a retryable error
- `SyncExecutor` records the failure
- `consecutiveFailures` increases
- `blockedUntil` is set by the backoff policy
- the row temporarily leaves the scoring pool while blocked

This demonstrates that the backend handles transient upstream errors without crashing or losing persisted task state.

### 7. Reset

Click `Reset`.

Expected behavior:

- demo tables are cleared
- seed data is recreated
- quota snapshot and event stream are reset

## Why Fail Next Exists

`Fail next` is not a separate sync path. It is a controlled demo input for the Strava boundary.

These controls exist so the demo can show the real retry/backoff behavior:

- retryable exception classification
- persisted failure counters
- `blockedUntil`
- scoring pool exclusion while blocked
- later recovery by normal scheduling

Without it, the demo would show only happy-path synchronization.

## Notes

- The demo is not a production application.
- It is a runnable consumer of the library modules.
- Scheduling, task execution, retry/backoff, cursor progress, scoring, and status persistence use the same code as the library.
