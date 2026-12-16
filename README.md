# Round-Robin Racing Game

A Java 17+ simulation for the CSE233 Operating Systems course at Alamein International University. Each car is a Java worker thread, while the main thread acts as a round-robin scheduler and grants one car a time slice at a time.

## Requirements and environment

- Java 17 or newer.
- No global Maven installation is needed. The Maven Wrapper downloads Maven 3.9.9 on its first run.
- Verified with OpenJDK 21.0.13 and the project Maven Wrapper.

## Build and test

On Windows PowerShell:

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
java -cp target/classes racing.Main
```

On Windows, the class path is `target\classes`:

```powershell
java -cp target\classes racing.Main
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

Options accept either `--cars 4` or `--cars=4` syntax. For example:

```text
java -cp target/classes racing.Main --cars 4 --distance 100 --quantum-ms 300 --speeds 4,5,6,7
```

The initial configuration is printed before any worker starts. Time quantum is defined as milliseconds of simulated running time: a turn runs `quantumMs / TICK_MS` ticks, each tick advances the car by its base speed, and `TICK_MS` is 100 ms. For example, a 300 ms quantum runs 3 ticks per turn. Quantum values that are not whole tick multiples are rejected so the number of ticks is unambiguous.

Speeds default to a deterministic value of 5 for every car and can be set explicitly with `--speeds` to reproduce a race. IDs are assigned in scheduler order starting at 1, with names `Car 1`, `Car 2`, and so on.

## Race behavior

- The scheduler cycles through the cars in ID order, skipping cars that have finished.
- Each car waits on its own condition until selected; the scheduler waits for turn completion before selecting the next car.
- Movement sleeps occur only inside the car's active turn. Shared position and status updates are guarded by the `RaceState` lock; the lock is not held during movement sleep.
- After every completed turn, the console displays cycle/turn information and an ASCII track for each car.
- The first car to reach or pass the finish line is announced as the winner. The race continues until all cars finish, then prints finishing order and final positions.
- Ctrl+C requests an early stop; the shutdown hook signals and joins the car threads.

See [docs/report.md](docs/report.md) for the architecture, scheduling algorithm, and shared-state synchronization table.