# Rate-limit Synchronization Experiment

## Purpose of This Document

This document is the source material for the experiment chapter of the bachelor thesis. It contains:

- the experiment goal,
- the definition of the compared models,
- the definition of the simulated population,
- the exact definition of the metrics and their aggregation,
- result tables,
- interpretation and conclusions,
- notes on interpretation limits.

The document is written so that it can be used to derive the academic experiment text without having to infer the methodology again.

## Experiment Goal

The goal of the experiment is to compare the proposed scheduler (`core`) with a simple baseline approach (`naive`) in an environment where:

- webhooks are not available,
- synchronization must work through polling,
- API read requests are limited by the quota `100 / 15 min` and `1000 / day`.

The experiment answers four main questions:

1. Does the proposed scheduler respect the rate limit more reliably than the baseline?
2. How well can it synchronize the historical backlog and new post-start activities?
3. How efficiently does it use the request budget?
4. How does it behave as the number of athletes grows and in cold-start mode?

## Source of Truth and Reproduction

The source of truth is the current experiment:

- `sync-experiments/src/test/java/io/github/rosinarasto/sync/experiment/SyncScalabilityExperimentTest.java`

The current report values are deterministic and were last verified against the experiment output on `2026-05-15`.

Reproduction:

```bash
./gradlew --no-daemon --console=plain :sync-experiments:test --tests io.github.rosinarasto.sync.experiment.SyncScalabilityExperimentTest --rerun-tasks
```

## Compared Models

### Proposed Scheduler (`core`)

`core` represents the production model for activity synchronization.

Used properties:

- tick every `1 minute`,
- candidate selection through the production `SyncOrchestrator`,
- scoring through `SyncScoringSettings.defaults()`,
- production `ActivitiesSyncTask`,
- production `ActivitiesSyncRunner`,
- production cursor state machine,
- production `nextBlockedUntilHint`,
- production `nextPriorityBoostHint`,
- production deterministic `24h` initial jitter when task statuses are initialized,
- no `cost` model,
- one execution = one runner step = at most one Strava read call.

Important interpretation consequence:

- `core` does not exhaust one selected athlete at once,
- instead, it proceeds through the state machine `LIST_IDS -> FETCH_DETAILS`,
- therefore, it targets quota-safe long-term operation rather than maximum aggressiveness in a single polling cycle.

### Baseline (`naive`)

`naive` represents a simple hourly polling baseline without quota-aware priority planning.

Used properties:

- polling every `1 hour`,
- round-robin traversal of athletes,
- fixed hourly batch size derived from the daily budget,
- no scoring,
- no `SyncOrchestrator`,
- no cursor state machine,
- no `blockedUntil`,
- no discovery backoff,
- when synchronizing a selected athlete, it scans the lookback window and fetches details for each ID that has not yet been stored.

Important interpretation consequence:

- after an athlete is selected, the baseline usually finishes that athlete's synchronization more aggressively,
- but at a larger scale it hits the rate limit more often and has no mechanism for long-term budget stabilization.

## Simulation Model

### Time Model

The simulation separates the historical backlog from the post-start flow.

- generated activity population: `28 days`,
- synchronization start: after `14 days`,
- evaluated runtime window: `14 days`,
- `core` tick: `1 minute`,
- `naive` tick: `1 hour`.

Two modes are used:

- `cold_start`: synchronization starts over a historical backlog that has not been fetched yet,
- `steady_state`: before the experiment starts, history is preloaded as already synchronized.

In steady-state, this specifically means:

- the task status has recent successful history,
- `fetchedUntil` is set to `SYNC_START_AT - 12h`,
- historical activities available before `SYNC_START_AT` are already stored in the persistence layer.

Consequence:

- `backlog_coverage_pct` is meaningful only for `cold_start`,
- in `steady_state`, the backlog is handled by initialization and this metric is not interpretable.

### Quota Model

The used read limits correspond to the Strava read budget:

- `100 / 15 min`,
- `1000 / day`.

### Population Size

Scenarios are evaluated for these athlete counts:

- `10, 50, 100, 250, 500, 1000, 2000, 5000, 10000`

### Athlete Profiles

The population is divided into profiles:

- `inactive`: `30 %`
- `low`: `30 %`
- `medium`: `25 %`
- `high`: `13 %`
- `ultra_high`: `2 %`

Profile behavior:

- `inactive`: `0` activities per day,
- `low`: probability `0.20` of generating `1` activity per day,
- `medium`: probability `0.50` of generating `1` activity per day,
- `high`: probability `0.85` of generating `1` activity per day,
- `ultra_high`: `2-4` activities per day.

### Intraday Patterns

Activity creation time during the day is modeled with four patterns:

- `uniform_day`,
- `morning_peak`,
- `evening_peak`,
- `two_peaks`.

The main scale comparisons in this report use the `two_peaks` pattern.

## Metrics

### Primary Metrics

The experiment uses these metrics:

- `429_total`: total number of rate-limit violations,
- `incident_windows`: number of 15-minute windows in which at least one `429` occurred,
- `backlog_coverage_pct`: share of historical activities created before synchronization start that were synchronized during the runtime window,
- `post_start_event_coverage_pct`: share of activities created after synchronization start that were synchronized,
- `post_start_avg_delay_min`: average synchronization delay in minutes for synchronized post-start activities,
- `synced_within_24h_pct`: share of post-start activities synchronized within `24 hours`,
- `inactive_requests`: read requests that did not bring a new activity.

### Secondary Diagnostic Metrics

The experiment also records more detailed inactive request types:

- `empty_page_discoveries`,
- `persisted_only_discoveries`,
- `no_activity_today_checks`,
- `future_activity_today_checks`.

These metrics help diagnose why empty requests occur, but the main tables report only the aggregated `inactive_requests`.

## Metric Aggregation

This is critical for correct interpretation.

### Backlog Metric

`backlog_coverage_pct`:

- is computed as one metric for the whole runtime window,
- is not averaged by day in the tables,
- is not interpreted in `steady_state`.

### Post-start Metrics

For each day `d`, the experiment computes:

- coverage of post-start activities created on that day,
- average delay for synchronized activities created on that day,
- share of activities synchronized within `24h`.

In the summary tables, these metrics are aggregated as an arithmetic mean over comparable days:

- `days 1-13`

The last day (`day 14`) is excluded from aggregation because it would be systematically biased by activities created shortly before the end of the experiment.

### Request Metrics

`429_total`, `incident_windows`, and `inactive_requests` are computed in the summary tables as a sum over days `1-13`.

## Results

### 1. Does the System Respect the Rate Limit?

Pattern `two_peaks`, aggregation over days `1-13`:

| Athletes | Cold core 429 | Cold naive 429 | Steady core 429 | Steady naive 429 |
|----------|---------------|----------------|-----------------|------------------|
| 10       | 0             | 0              | 0               | 0                |
| 50       | 0             | 26             | 0               | 0                |
| 100      | 0             | 43             | 0               | 0                |
| 250      | 0             | 230            | 0               | 0                |
| 500      | 0             | 497            | 0               | 0                |
| 1000     | 0             | 1298           | 0               | 241              |
| 2000     | 0             | 2014           | 0               | 849              |
| 5000     | 0             | 2361           | 0               | 1279             |
| 10000    | 0             | 1923           | 0               | 1184             |

Interpretation:

- `core` remains quota-safe in all scenarios,
- `naive` starts hitting the rate limit regularly at a larger scale,
- the main advantage of `core` in this area is robustness, not only a better average request distribution.

### 2. How Quickly Do I Get the Data?

Pattern `two_peaks`, aggregation:

- `backlog_coverage_pct`: value for the whole runtime window,
- post-start coverage and delay: average over days `1-13`.

#### Cold Start

| Athletes | Core backlog cov (%) | Naive backlog cov (%) | Core post-start cov (%) | Naive post-start cov (%) | Core post-start delay (min) | Naive post-start delay (min) |
|----------|----------------------|-----------------------|-------------------------|--------------------------|-----------------------------|------------------------------|
| 10       | 100.00               | 100.00                | 100.00                  | 100.00                   | 583.21                      | 31.22                        |
| 50       | 100.00               | 100.00                | 100.00                  | 100.00                   | 859.59                      | 71.15                        |
| 100      | 100.00               | 100.00                | 99.20                   | 100.00                   | 843.94                      | 150.48                       |
| 250      | 99.61                | 96.17                 | 98.51                   | 100.00                   | 859.72                      | 416.05                       |
| 500      | 94.42                | 85.27                 | 99.22                   | 100.00                   | 1147.12                     | 1302.07                      |
| 1000     | 60.95                | 51.17                 | 71.23                   | 72.65                    | 2417.35                     | 3278.95                      |
| 2000     | 30.55                | 31.27                 | 35.63                   | 39.49                    | 2554.36                     | 3908.63                      |
| 5000     | 12.05                | 13.86                 | 14.65                   | 13.75                    | 2611.50                     | 4829.34                      |
| 10000    | 6.31                 | 4.46                  | 7.39                    | 8.89                     | 2449.10                     | 6133.52                      |

#### Steady-state

Note:

- `backlog coverage` is not reported in steady-state because the backlog is preloaded as already synchronized during initialization.

| Athletes | Core post-start cov (%) | Naive post-start cov (%) | Core post-start delay (min) | Naive post-start delay (min) |
|----------|-------------------------|--------------------------|-----------------------------|------------------------------|
| 10       | 100.00                  | 100.00                   | 712.71                      | 31.22                        |
| 50       | 99.32                   | 100.00                   | 796.58                      | 71.15                        |
| 100      | 99.60                   | 100.00                   | 848.12                      | 146.09                       |
| 250      | 99.45                   | 100.00                   | 863.55                      | 301.47                       |
| 500      | 99.52                   | 100.00                   | 870.49                      | 665.46                       |
| 1000     | 99.14                   | 91.41                    | 847.39                      | 1493.17                      |
| 2000     | 79.56                   | 53.68                    | 3668.42                     | 2590.52                      |
| 5000     | 36.92                   | 22.86                    | 4165.63                     | 4342.95                      |
| 10000    | 19.10                   | 11.94                    | 4841.85                     | 5884.97                      |

Interpretation:

- at a small scale, the baseline is strong in delay because it processes a selected athlete aggressively and immediately,
- in cold start, `core` is more conservative, but gains an advantage in backlog coverage and, from medium scale onward, also in delay,
- at `1000` athletes, `core` is better in backlog coverage and delay, but still slightly loses in post-start coverage,
- in steady-state, the profile changes: from `1000` athletes upward, `core` usually wins in post-start coverage and often also in delay,
- at `2000` athletes, `core` has higher coverage but worse delay, so it does not win uniformly across all metrics.

### 3. How Well Is the Budget Used?

Pattern `two_peaks`, aggregation over days `1-13`:

| Athletes | Cold core inactive | Cold naive inactive | Steady core inactive | Steady naive inactive |
|----------|--------------------|---------------------|----------------------|-----------------------|
| 10       | 119                | 3047                | 115                  | 3052                  |
| 50       | 557                | 6240                | 560                  | 6298                  |
| 100      | 1086               | 6014                | 1068                 | 6109                  |
| 250      | 2570               | 5236                | 2702                 | 5512                  |
| 500      | 4354               | 4238                | 5206                 | 4597                  |
| 1000     | 4543               | 3474                | 4921                 | 3906                  |
| 2000     | 4636               | 2862                | 3664                 | 3467                  |
| 5000     | 4559               | 2995                | 3137                 | 3621                  |
| 10000    | 4352               | 3102                | 2421                 | 3497                  |

Interpretation:

- at a small scale, `core` is more economical than the baseline because discovery backoff limits unnecessary polling requests,
- at `500-1000` athletes, `core` still has many empty discovery checks,
- in steady-state, the situation improves at a larger scale,
- from `2000+` athletes, `core` can already be more economical or comparable with the baseline in steady-state.

### 4. What Happens in the Stress Scenario?

In this report, the stress scenario is represented by `cold_start` over a 28-day population.

The scheduler must handle all of these at once:

- historical backlog,
- new activities created during the runtime window,
- fixed read limit `100 / 15 min` and `1000 / day`.

For `1000` athletes and pattern `two_peaks`, aggregation over days `1-13`:

- backlog coverage: `core 60.95 %`, `naive 51.17 %`
- post-start coverage: `core 71.23 %`, `naive 72.65 %`
- post-start delay: `core 2417.35 min`, `naive 3278.95 min`
- `429_total`: `core 0`, `naive 1298`

Interpretation:

- in cold start, the baseline has only slightly higher post-start coverage,
- `core` is better in backlog coverage and delay,
- the main difference, however, is robustness: the baseline pays for its throughput with massive rate-limit violations,
- `core` remains quota-safe even in an overload-like mode.

## Impact of Intraday Activity Distribution

For `1000` athletes and `cold_start`, aggregation over days `1-13`:

| Pattern      | Core backlog cov (%) | Naive backlog cov (%) | Core post-start cov (%) | Naive post-start cov (%) | Core post-start delay (min) | Naive post-start delay (min) |
|--------------|----------------------|-----------------------|-------------------------|--------------------------|-----------------------------|------------------------------|
| uniform_day  | 60.89                | 50.79                 | 70.96                   | 72.56                    | 2432.56                     | 3310.03                      |
| morning_peak | 60.56                | 50.25                 | 71.10                   | 72.99                    | 2439.34                     | 3323.79                      |
| evening_peak | 61.47                | 51.93                 | 70.84                   | 72.22                    | 2334.00                     | 3240.86                      |
| two_peaks    | 60.95                | 51.17                 | 71.23                   | 72.65                    | 2417.35                     | 3278.95                      |

Interpretation:

- the intraday pattern changes the results only slightly,
- the ordering of models does not change substantially between patterns,
- the dominant factor is not the activity distribution during the day, but scale and whether the system is in cold-start or steady-state mode.

## Main Findings

1. `core` keeps the rate limit at `0` violations in all scenarios.
2. `naive` remains a very strong baseline at small scale, especially in delay.
3. `core` has a different profile than the baseline:
   - in cold start, it is more conservative,
   - in steady-state at larger scale, it brings better post-start coverage and often also better freshness.
4. The production `24h` init jitter significantly improved cold-start behavior without violating the rate limit.
5. `backlog coverage` is not a suitable steady-state metric because the steady-state backlog is marked as already synchronized during initialization.
6. At `1000+` athletes, `core` provides real practical value, mainly in quota-safe operation and in steady-state.
7. The main weakness of `core` remains cold-start throughput at `2000+` athletes, where the scenario is closer to overload than to normal onboarding.

## Conclusion

The most honest conclusion from the current experiment is:

- at a small scale, the hourly polling baseline is still very strong and often faster,
- the proposed scheduler brings the clearest benefit where the baseline starts hitting quota limits or where long-term stable operation is needed,
- from medium scale upward, especially in steady-state, `core` appears to be the more practically meaningful solution,
- the main advantage of `core` is not maximum immediate throughput, but robust synchronization without `429`, better budget planning, and better maintainability as the number of users grows.

From the perspective of the bachelor thesis goal, this means:

- the proposed approach meets the goal of quota-safe synchronization,
- empirically, it brings value mainly at higher scale and in steady-state operation,
- at the same time, there is still room for improvement in cold-start throughput and in reducing empty discovery requests.

## Notes for Writing the Thesis Chapter

When writing the chapter, it is useful to keep these interpretation rules:

- do not compare `backlog coverage` in steady-state,
- always state explicitly that post-start coverage and delay in the summary tables are averaged over days `1-13`,
- for delay, emphasize that it is computed only for synchronized activities,
- at high scale, do not interpret low baseline delay as a clear win if the baseline synchronizes only a small subset of activities,
- explicitly separate:
  - quota safety,
  - coverage,
  - freshness,
  - budget efficiency.
