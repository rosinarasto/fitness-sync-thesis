# fitness-sync demo app

Runnable Spring Boot application for demonstrating `fitness-sync` during a thesis defense.

The demo embeds the real library modules:

- `sync-core`
- `sync-adapter-strava`

Only the external Strava boundary is replaced by demo implementations so the app can run offline without OAuth credentials or real Strava HTTP calls.

## Run

From the repository root, the most environment-independent option is Docker:

```bash
./run-demo-docker.sh
```

On Windows:

```bat
run-demo-docker.bat
```

This path does not require local Java or Gradle. Docker builds the demo with JDK 17 inside the container.

If Java 17+ is available locally, run the Gradle-wrapper based script:

```bash
./run-demo.sh
```

On Windows:

```bat
run-demo.bat
```

The equivalent direct Gradle command is:

```bash
./gradlew :sync-demo-app:run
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

The UI is the intended entry point for supervisors/opponents. The REST API is used by the UI internally. The database is in-memory and is seeded on startup.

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

That means the scheduling, scoring, cursor, retry, and persistence behavior is the same code path as a real embedding application. The only simulated part is the external Strava service and the application-specific sink storage.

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

### Demo Athletes

Shows seeded athletes and current demo upstream state.

The per-athlete buttons arm a controlled failure:

- `Fail activities`
- `Fail weight`

The failure is consumed only by the next execution of that athlete/task.

### sync_task_status

Shows persisted core task status rows.

Important columns:

- `Pool`: whether this row is currently eligible for scoring/candidate selection
- `Score`: score from the real `SyncScoringService`
- `Boost`: persisted `priority_boost`
- `Failures`: consecutive retryable failures
- `Blocked until`: retry/backoff or discovery cooldown
- `Cursor`: activities cursor phase and remaining pending details

For `WEIGHT`, only rows with `priority_boost > 0` enter the scoring pool. This mirrors the real core repository query used by `SyncTaskStatusService`.

Each row has task-specific scheduling actions:

- `Boost`: calls the real manual boost service for that athlete/task

### Activity Cursor Table

Shows the Strava activities cursor table.

Activities sync is intentionally bounded:

- `LIST_IDS` performs one list-page request
- `FETCH_DETAILS` fetches one activity detail per task execution

This makes long activity backlogs visible without one tick doing unbounded work.

### Persisted Sink Data

Shows records written through the demo `StravaDataSink`.

These rows prove that the real adapter task reached the application sink boundary:

- activities from `persistActivity(...)`
- weights from `persistWeight(...)`

### Rate-limit Snapshot

Shows the current demo rate-limit budget consumed by Strava client calls.

`Run tick` uses the real rate-limit-aware planner. The default tick button calls `SyncEngine.tick()` with the core default interval of 1 minute.

### Event Stream

Shows a readable trace of important operations:

- demo Strava list/detail/weight calls
- manual boost actions
- armed failures
- retries/backoff
- reset events

## Demo Scenarios

### 1. Normal Scheduling

Click `Run tick`.

Expected behavior:

- the real `SyncEngine` computes candidates
- one or more eligible tasks execute according to rate-limit budget
- activity cursor or sink rows change
- event stream records what happened

### 2. Manual Boost

Click `Boost` on a specific task row.

Expected behavior:

- `priority_boost` increases for that exact task
- the row becomes more likely to be selected
- a `WEIGHT` task enters the scoring pool only after it has boost

### 3. Bounded Activities Cursor

Run ticks repeatedly while an activities cursor is in `FETCH_DETAILS`.

Expected behavior:

- each tick fetches at most one pending activity detail
- `pendingIndex` increases
- `pendingRemaining` decreases
- `priority_boost` decreases by 1 after each fetched detail
- when the cursor completes, it is deleted and core clears the remaining boost/overrides

### 4. Retry/Backoff

Click `Fail activities` or `Fail weight` on a specific athlete card, then run a tick that selects that athlete/task.

Expected behavior:

- the demo Strava client throws a retryable error
- `SyncExecutor` records the failure
- `consecutiveFailures` increases
- `blockedUntil` is set by the backoff policy
- the row temporarily leaves the scoring pool while blocked

This is useful in a defense because it demonstrates that the backend handles transient upstream errors without crashing or losing persisted task state.

### 5. Reset

Click `Reset`.

Expected behavior:

- demo tables are cleared
- seed data is recreated
- quota snapshot and event stream are reset

## Why Fail Next Exists

`Fail activities` and `Fail weight` are not separate sync paths. They are controlled demo inputs for the Strava boundary.

It exists so the demo can show the real retry/backoff behavior:

- retryable exception classification
- persisted failure counters
- `blockedUntil`
- scoring pool exclusion while blocked
- later recovery by normal scheduling

Without it, the defense demo would show only happy-path synchronization.

## Notes

- The demo is intentionally not a production application.
- It is a runnable consumer of the library modules.
- The important part is that scheduling, task execution, retry/backoff, cursor progress, scoring, and status persistence use the same code as the library.
