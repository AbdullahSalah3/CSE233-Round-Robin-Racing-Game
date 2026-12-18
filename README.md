# Round-Robin Racing Game

A Java 17+ simulation for the CSE233 Operating Systems course at Alamein International University. Each car is a Java worker thread, while the main thread acts as a round-robin scheduler and grants one car a time slice at a time.

## Project structure

```text
round-robin-racing-game/
├── pom.xml, mvnw, mvnw.cmd, README.md, .gitignore
├── scripts/                  run.bat, run.sh
├── docs/
│   ├── report/               report.md
│   ├── test-evidence/        test instructions and scripted cases
│   ├── screenshots/          screenshot placeholders/artifacts
│   └── team-roles.md
└── src/
    ├── main/java/racing/
    │   ├── app/              Main
    │   ├── config/           RaceConfig
    │   ├── model/            Car, CarStatus, CarSnapshot, RaceResult, RaceEvent, WeatherCondition
    │   ├── state/            RaceState
    │   ├── worker/           CarWorker
    │   ├── scheduler/        RoundRobinScheduler
    │   ├── ui/               TrackRenderer
    │   └── bonus/            WeatherThread
    └── test/java/racing/
        ├── config/ model/ state/ worker/ scheduler/ ui/ bonus/
        └── integration/      concurrency and shutdown tests
```

- `racing.app` contains the CLI entry point and coordinates the application.
- `racing.config` contains validated race settings and CLI parsing.
- `racing.model` contains cars, snapshots, results, and weather/event value types; it depends only on the Java standard library.
- `racing.state` owns lock-protected race data and depends on configuration and model.
- `racing.worker` runs car threads using shared state and configuration.
- `racing.scheduler` coordinates worker turns and depends on state, model, UI, and optional bonus behavior.
- `racing.ui` renders race snapshots using model and state data.
- `racing.bonus` contains the optional weather thread and depends on state and model.
- `racing.integration` contains cross-package concurrency and shutdown tests; the remaining test packages mirror their corresponding main packages.

`RaceEvent` and `WeatherCondition` are model value types rather than bonus implementation classes so `racing.state` does not depend back on `racing.bonus`, keeping the runtime package graph acyclic.

## Requirements and environment

- Java 17 or newer.
- No global Maven installation is needed. The Maven Wrapper downloads Maven 3.9.9 on its first run.
- Verified with OpenJDK 21.0.13 and the project Maven Wrapper.

## Build and test

On Windows PowerShell :

```powershell
.\mvnw.cmd -q test
.\mvnw.cmd package
```

On macOS/Linux:

```text
./mvnw -q test
./mvnw package
```

Run the race after compiling:

```text
java -cp target/classes racing.app.Main
```

On Windows, the class path is `target\classes`:

```powershell
java -cp target\classes racing.app.Main
```

Alternatively, launch through the platform script from any directory:

```powershell
.\scripts\run.bat --cars 4 --distance 100 --quantum-ms 300 --speeds 4,5,6,7
```

```text
./scripts/run.sh --cars 4 --distance 100 --quantum-ms 300 --speeds 4,5,6,7
```

The six required scripted test cases can be run on Windows from the project root with `& .\docs\test-evidence\run-required-cases.ps1`. Results and the test-to-requirement mapping are in [docs/test-evidence](docs/test-evidence/README.md).

## Configuration and input

The application accepts command-line options; omitted options use these defaults:

| Option | Default | Validation |
| --- | --- | --- |
| `--cars N` | `4` | At least 3 cars. |
| `--distance N` | `100` units | Positive integer finish-line distance. |
| `--quantum-ms N` | `200` ms | Positive multiple of `TICK_MS` (`100` ms). |
| `--speeds S1,S2,...` | `5` units/tick per car | Exactly one positive integer speed per car. |
| `--weather` | Disabled | Enables the optional weather and random event thread. |
| `--seed N` | `233` | Signed 64-bit seed for weather/event random choices. |

Options accept either `--cars 4` or `--cars=4` syntax. For example:

```text
java -cp target/classes racing.app.Main --cars 4 --distance 100 --quantum-ms 300 --speeds 4,5,6,7 --weather --seed 42
```

The initial configuration is printed before any worker starts. Time quantum is defined as milliseconds of simulated running time: a turn runs `quantumMs / TICK_MS` ticks, each tick advances the car by its base speed (subject to weather effects when enabled), and `TICK_MS` is 100 ms. For example, a 300 ms quantum runs 3 ticks per turn. Quantum values that are not whole tick multiples are rejected so the number of ticks is unambiguous.

Speeds default to a deterministic value of 5 for every car and can be set explicitly with `--speeds`. IDs are assigned in scheduler order starting at 1, with names `Car 1`, `Car 2`, and so on. Weather is disabled unless `--weather` is present; `--seed` fixes the random choices for a given run/timing.

## Race behavior

- The scheduler cycles through the cars in ID order, skipping cars that have finished.
- Each car waits on its own condition until selected; the scheduler waits for turn completion before selecting the next car.
- Movement sleeps occur only inside the car's active turn. Shared position and status updates are guarded by the `racing.state.RaceState` lock; the lock is not held during movement sleep.
- After every completed turn, the console displays cycle/turn information and an ASCII track for each car. Waiting cars show `WAITING`, the car that just took its turn shows `RUNNING`, and finishers show `FINISHED`; `BLOCKED` is reserved for an actual bonus-effect block.
- The first car to reach or pass the finish line is announced as the winner. The race continues until all cars finish, then prints finishing order and final positions.
- In weather mode, a separate `racing.bonus.WeatherThread` updates conditions every 250 ms: clear uses a 1.0 multiplier, rain 0.75, and fog 0.5 (rounded to at least 1 movement unit). Weather is captured under the state lock at the start of each turn, applied for that turn, and shown on its track line. Each update draws a 10% obstacle chance (no movement for one tick) and a 10% boost chance (adds one base-speed step); pending events remain queued until the targeted car's next tick.
- Ctrl+C requests an early stop; the shutdown hook signals and joins the car and optional weather threads.

Example weather-mode output excerpt (the turn-start weather was `CLEAR`):

```text
Cycle 1, turn 1 - Car 1 ran | Weather: CLEAR
[Car 1 |----->                        | 3/15 RUNNING]
[Car 2 |>                             | 0/15 WAITING]
[Car 3 |>                             | 0/15 WAITING]
Cycle 1, turn 2 - Car 2 ran | Weather: CLEAR
[Car 1 |----->                        | 3/15 WAITING]
[Car 2 |------->                      | 4/15 RUNNING]
[Car 3 |>                             | 0/15 WAITING]
```

See [docs/report/report.md](docs/report/report.md) for the architecture, scheduling algorithm, and shared-state synchronization table.