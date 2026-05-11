# Experiment synchronizacie pri rate limite

## Ucel dokumentu

Tento dokument je zdrojovy podklad pre text kapitoly o experimente v bakalarskej praci. Obsahuje:

- ciel experimentu,
- definiciu porovnavanych modelov,
- definiciu simulovanej populacie,
- presnu definiciu metrík a sposobu ich agregacie,
- tabulky s vysledkami,
- interpretaciu a zavery,
- upozornenia na limity interpretacie.

Dokument je pisany tak, aby z neho bolo mozne priamo vytvorit akademicky text bez dalsieho domyslania metodiky.

## Ciel experimentu

Cielom experimentu je porovnat navrhnuty scheduler (`core`) s jednoduchym baseline pristupom (`naive`) v prostredi, kde:

- nie su k dispozicii webhooky,
- synchronizacia musi fungovat pollingom,
- API read requesty su limitovane kvotou `100 / 15 min` a `1000 / den`.

Experiment odpoveda na styri hlavne otazky:

1. Respektuje navrhnuty scheduler rate limit spolahlivejsie ako baseline?
2. Aka je jeho schopnost synchronizovat historicky backlog a nove post-start aktivity?
3. Ako efektivne vyuziva request budget?
4. Ako sa sprava pri narastajucom pocte atletov a v cold-start rezime?

## Zdroj pravdy a reprodukcia

Zdrojom pravdy je aktualny experiment:

- [SyncScalabilityExperimentTest.java](/Users/rastislavrosina/school/fitness-sync/sync-adapter-strava/src/test/java/io/github/rosinarasto/sync/core/experiment/SyncScalabilityExperimentTest.java)

Aktualny report vychadza z behu zo dna `2026-04-20`.

Reprodukcia:

```bash
./gradlew --no-daemon --console=plain :sync-adapter-strava:test --tests io.github.rosinarasto.sync.core.experiment.SyncScalabilityExperimentTest --rerun-tasks
```

## Porovnavane modely

### Navrhnuty scheduler (`core`)

`core` reprezentuje produkcny model synchronizacie aktivit.

Pouzite vlastnosti:

- tick kazdu `1 minutu`,
- vyber kandidatov cez produkcny `SyncOrchestrator`,
- scoring cez `SyncScoringSettings.defaults()`,
- produkcny `ActivitiesSyncTask`,
- produkcny `ActivitiesSyncRunner`,
- produkcny cursor state machine,
- produkcny `nextBlockedUntilHint`,
- produkcny `nextPriorityBoostHint`,
- produkcny deterministic `24h` initial jitter pri inicializacii task statusov,
- bez `cost` modelu,
- jedna exekucia = jeden runner krok = najviac jeden Strava read call.

Interpretacne dolezity dosledok:

- `core` nevycerpa vybraneho atleta naraz,
- ale postupuje cez stavovy automat `LIST_IDS -> FETCH_DETAILS`,
- preto cieli na quota-safe dlhodobu prevadzku, nie na maximalnu agresivitu jedneho pollu.

### Baseline (`naive`)

`naive` reprezentuje jednoduchy hourly polling baseline bez planovania quota-aware priorit.

Pouzite vlastnosti:

- polling kazdu `1 hodinu`,
- round-robin prechod cez atletov,
- pevny hourly batch size odvodeny z denneho budgetu,
- bez scoringu,
- bez `SyncOrchestrator`,
- bez cursor state machine,
- bez `blockedUntil`,
- bez discovery backoff,
- pri synchronizacii vybraneho atleta prejde lookback okno a pre kazde este neulozene ID stiahne detail.

Interpretacne dolezity dosledok:

- baseline po vybere atleta spravidla dorobi celu jeho synchronizaciu agresivnejsie,
- ale pri vacsom scale castejsie naraza na rate limit a nema mechanizmus na dlhodobu stabilizaciu budgetu.

## Simulacny model

### Casovy model

Simulacia pracuje s oddelenim historickeho backlogu a post-start toku.

- generovana populacia aktivit: `28 dni`,
- start synchronizacie: po `14 dnoch`,
- vyhodnocovane runtime okno: `14 dni`,
- `core` tick: `1 minuta`,
- `naive` tick: `1 hodina`.

Pouzivaju sa dva rezimy:

- `cold_start`: sync startuje nad historicky nenatiahnutym backlogom,
- `steady_state`: historia je pred startom experimentu prednahrata ako uz zosynchronizovana.

V steady-state to konkretne znamena:

- task status ma nedavnu uspesnu historiu,
- `fetchedUntil` je nastavene na `SYNC_START_AT - 12h`,
- historicke aktivity dostupne pred `SYNC_START_AT` su v persistence vrstve uz ulozene.

Dosledok:

- `backlog_coverage_pct` ma zmysel iba pre `cold_start`,
- v `steady_state` je backlog inicializacne vyrieseny a tato metrika nie je interpretovatelna.

### Quota model

Pouzite read limity zodpovedaju Strava read budgetu:

- `100 / 15 min`,
- `1000 / den`.

### Velkost populacie

Scenare sa vyhodnocuju pre pocty atletov:

- `10, 50, 100, 250, 500, 1000, 2000, 5000, 10000`

### Profily atletov

Populacia je rozdelena do profilov:

- `inactive`: `30 %`
- `low`: `30 %`
- `medium`: `25 %`
- `high`: `13 %`
- `ultra_high`: `2 %`

Spravanie profilov:

- `inactive`: `0` aktivit za den,
- `low`: pravdepodobnost `0.20`, ze vygeneruje `1` aktivitu za den,
- `medium`: pravdepodobnost `0.50`, ze vygeneruje `1` aktivitu za den,
- `high`: pravdepodobnost `0.85`, ze vygeneruje `1` aktivitu za den,
- `ultra_high`: `2-4` aktivity za den.

### Intraday patterny

Cas vzniku aktivit pocas dna je modelovany styrmi patternmi:

- `uniform_day`,
- `morning_peak`,
- `evening_peak`,
- `two_peaks`.

Hlavne scale porovnania v reporte su robene nad patternom `two_peaks`.

## Metriky

### Primarne metriky

Experiment pouziva tieto metriky:

- `429_total`: celkovy pocet prekroceni limitu,
- `incident_windows`: pocet 15-minutovych okien, v ktorych sa objavilo aspon jedno `429`,
- `backlog_coverage_pct`: podiel historickych aktivit vytvorenych pred startom syncu, ktore boli pocas runtime okna zosynchronizovane,
- `post_start_event_coverage_pct`: podiel aktivit vzniknutych po starte syncu, ktore boli zosynchronizovane,
- `post_start_avg_delay_min`: priemerne oneskorenie synchronizacie v minutach pre zosynchronizovane post-start aktivity,
- `synced_within_24h_pct`: podiel post-start aktivit zosynchronizovanych do `24 hodin`,
- `inactive_requests`: read requesty, ktore nepriniesli novu aktivitu.

### Sekundarne diagnosticke metriky

Experiment zaznamenava aj detailnejsie typy neaktivnych requestov:

- `empty_page_discoveries`,
- `persisted_only_discoveries`,
- `no_activity_today_checks`,
- `future_activity_today_checks`.

Tieto metriky pomahaju diagnostikovat, preco vznikaju prazdne requesty, ale v hlavnych tabulkach sa reportuju len agregovane `inactive_requests`.

## Sposob agregacie metrik

Toto je kriticky dolezite pre spravnu interpretaciu.

### Backlog metrika

`backlog_coverage_pct`:

- je pocitana ako jedna metrika za cele runtime okno,
- v tabulkach sa neaveraguje po dnoch,
- v `steady_state` sa neinterpretuje.

### Post-start metriky

Pre kazdy den `d` sa v experimente pocita denne:

- coverage post-start aktivit daneho dna,
- priemerne oneskorenie pre zosynchronizovane aktivity daneho dna,
- podiel aktivit zosynchronizovanych do `24h`.

V sumarizacnych tabulkach sa tieto metriky agreguju ako aritmeticky priemer cez porovnatelne dni:

- `days 1-13`

Posledny den (`day 14`) sa z agregacie vylucuje, pretoze by bol systematicky skresleny aktivitami vzniknutymi tesne pred koncom experimentu.

### Requestove metriky

`429_total`, `incident_windows` a `inactive_requests` sa v sumarizacnych tabulkach pocitaju ako sucet cez dni `1-13`.

## Vysledky

### 1. Respektuje system rate limit?

Pattern `two_peaks`, agregacia cez dni `1-13`:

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

Interpretacia:

- `core` ostava quota-safe vo vsetkych scenaroch,
- `naive` zacina pri vacsom scale pravidelne narazat na rate limit,
- hlavna vyhoda `core` v tejto oblasti je robustnost, nie len priemerne lepsie rozdelenie requestov.

### 2. Ako rychlo dostavam data?

Pattern `two_peaks`, agregacia:

- `backlog_coverage_pct`: hodnota za cele runtime okno,
- post-start coverage a delay: priemer cez dni `1-13`.

#### Cold start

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

Poznamka:

- `backlog coverage` sa v steady-state neuvadza, lebo backlog je inicializacne prednahraty ako uz zosynchronizovany.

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

Interpretacia:

- pri malom scale je baseline v delay silny, pretoze vybraneho atleta spracuje agresivne a hned,
- pri cold starte je `core` konzervativnejsi, ale ziskava vyhodu v backlog coverage a od stredneho scale aj v delay,
- pri `1000` atletoch je `core` lepsi v backlog coverage aj delay, ale este mierne prehrava v post-start coverage,
- v steady-state sa profil otaca: `core` od `1000` atletov vyssie spravidla vyhrava v post-start coverage a casto aj v delay,
- pri `2000` atletoch ma `core` vyssie coverage, ale horsi delay; teda nevyhrava uniformne vo vsetkych metrikach.

### 3. Ako dobre vyuzivam budget?

Pattern `two_peaks`, agregacia cez dni `1-13`:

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

Interpretacia:

- pri malom scale je `core` uspornejsi nez baseline, pretoze discovery backoff obmedzuje zbytocne polling requesty,
- pri `500-1000` atletoch ma `core` stale vela prazdnych discovery kontrol,
- v steady-state sa pri vacsom scale situacia zlepsuje,
- od `2000+` atletov vie byt `core` v steady-state uz uspornejsi alebo porovnatelny s baseline.

### 4. Co sa stane pri stres scenari?

V tomto reporte je stres scenar reprezentovany `cold_start` nad 28-dnovou populaciou.

Scheduler musi naraz riesit:

- historicky backlog,
- nove aktivity vznikajuce pocas runtime okna,
- pevny read limit `100 / 15 min` a `1000 / den`.

Pre `1000` atletov a pattern `two_peaks`, agregacia cez dni `1-13`:

- backlog coverage: `core 60.95 %`, `naive 51.17 %`
- post-start coverage: `core 71.23 %`, `naive 72.65 %`
- post-start delay: `core 2417.35 min`, `naive 3278.95 min`
- `429_total`: `core 0`, `naive 1298`

Interpretacia:

- baseline ma v cold starte len mierne vyssie post-start coverage,
- `core` je lepsi v backlog coverage a v delay,
- hlavny rozdiel je ale robustnost: baseline plati za svoj throughput masivnym porusovanim rate limitu,
- `core` ostava quota-safe aj v overload-like rezime.

## Vplyv rozlozenia aktivit pocas dna

Pre `1000` atletov a `cold_start`, agregacia cez dni `1-13`:

| Pattern      | Core backlog cov (%) | Naive backlog cov (%) | Core post-start cov (%) | Naive post-start cov (%) | Core post-start delay (min) | Naive post-start delay (min) |
|--------------|----------------------|-----------------------|-------------------------|--------------------------|-----------------------------|------------------------------|
| uniform_day  | 60.89                | 50.79                 | 70.96                   | 72.56                    | 2432.56                     | 3310.03                      |
| morning_peak | 60.56                | 50.25                 | 71.10                   | 72.99                    | 2439.34                     | 3323.79                      |
| evening_peak | 61.47                | 51.93                 | 70.84                   | 72.22                    | 2334.00                     | 3240.86                      |
| two_peaks    | 60.95                | 51.17                 | 71.23                   | 72.65                    | 2417.35                     | 3278.95                      |

Interpretacia:

- intraday pattern meni vysledky len mierne,
- poradie modelov sa medzi patternmi zasadnym sposobom nemeni,
- dominantnym faktorom nie je rozlozenie aktivit pocas dna, ale scale a to, ci je system v cold-start alebo steady-state rezime.

## Hlavne zistenia

1. `core` drzi rate limit vo vsetkych scenaroch na `0` prekroceniach.
2. `naive` ostava velmi silny baseline pri malom scale, najma v delay.
3. `core` ma iny profil nez baseline:
   - v cold starte je konzervativnejsi,
   - v steady-state pri vacsom scale prinasa lepsiu post-start coverage a casto aj lepsiu freshness.
4. Produkcny `24h` init jitter vyrazne zlepsil cold-start spravanie bez porusenia rate limitu.
5. `backlog coverage` nie je vhodna steady-state metrika, pretoze steady-state backlog je inicializacne oznaceny ako uz zosynchronizovany.
6. Pri `1000+` atletoch ma `core` realny prakticky prinos, hlavne v quota-safe prevadzke a v steady-state.
7. Hlavna slabina `core` zostava throughput cold startu pri `2000+` atletoch, kde uz ide skor o overload rezim nez o bezny onboarding.

## Zaver

Najpoctivejsi zaver z aktualneho experimentu je tento:

- pri malom scale je hourly polling baseline stale velmi silny a casto rychlejsi,
- navrhnuty scheduler ma najvyraznejsi prinos tam, kde uz baseline naraza na quota limity alebo je potrebna dlhodobo stabilna prevadzka,
- od stredneho scale vyssie, najma v steady-state, sa `core` ukazuje ako prakticky zmysluplnejsie riesenie,
- hlavna vyhoda `core` nie je maximalny okamzity throughput, ale robustna synchronizacia bez `429`, s lepsim planovanim budgetu a s lepsou udrzatelnostou pri raste poctu uzivatelov.

Z pohladu ciela bakalarskej prace to znamena:

- navrhnuty pristup splna ciel quota-safe synchronizacie,
- empiricky prinasa prinos najma vo vyssom scale a v steady-state prevadzke,
- ale zaroven ma stale priestor na zlepsenie v cold-start throughput a v redukcii prazdnych discovery requestov.

## Poznamky pre spracovanie kapitoly

Pri pisani kapitoly je vhodne zachovat tieto interpretacne pravidla:

- neporovnavat `backlog coverage` v steady-state,
- vzdy explicitne uviest, ze post-start coverage a delay su v sumarizacnych tabulkach priemerovane cez dni `1-13`,
- pri delay zdoraznit, ze sa pocita len pre zosynchronizovane aktivity,
- pri vysokom scale neinterpretovat nizky delay baseline ako jednoznacnu vyhru, ak baseline synchronizuje len malu podmnozinu aktivit,
- explicitne oddelit:
  - quota-safety,
  - coverage,
  - freshness,
  - budget efficiency.
