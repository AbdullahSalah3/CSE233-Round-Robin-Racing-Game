# Round-Robin Racing Game — Design Report

## Overview

The program models each car as a Java worker thread. The main thread is the scheduler: it grants one active car a time slice, waits for that car to complete its turn, then advances cyclically to the next unfinished car. A shared `RaceState` protects all mutable race data with a `ReentrantLock` and condition variables.

## Runtime components

| Component | Responsibility |
| --- | --- |
| `racing.app.Main` | Parses and validates CLI arguments, prints the initial configuration, and installs the shutdown hook. |
| `racing.config.RaceConfig` | Immutable validated race settings, defaults, base speeds, and `quantumMs / TICK_MS` conversion. |
| `racing.model.Car` / `racing.model.CarStatus` | Car identity, base speed, position, and legal `WAITING`, `RUNNING`, `FINISHED`, and `BLOCKED` states. |
| `racing.state.RaceState` | Shared positions, statuses, active turn, race flags, finish order, cycle/turn counters, weather, pending events, lock, and conditions. |
| `racing.worker.CarWorker` | Waits for its turn, performs movement ticks, and reports turn completion. |
| `racing.scheduler.RoundRobinScheduler` | Starts and joins workers, grants cyclic turns, skips finished cars, reports progress, and handles stop requests. |
| `racing.ui.TrackRenderer` | Formats cycle/turn and per-car ASCII track snapshots. |
| `racing.model.RaceResult` | Immutable result snapshot, winner announcement, finish order, and final positions. |
| `racing.bonus.WeatherThread` | When enabled, updates weather and seeded random events on a timed condition wait. |
| `racing.model.WeatherCondition` / `racing.model.RaceEvent` | Weather multipliers and one-tick obstacle/boost effects. |

## Time quantum and movement

`TICK_MS` is 100 milliseconds. The configurable quantum is milliseconds of simulated running time; each car runs `quantumMs / TICK_MS` ticks per turn and advances by its base speed on every tick when weather is disabled. For example, a 300 ms quantum produces 3 ticks per turn. Quantum values must be positive multiples of 100 ms so the tick count is always an integer. The car sleeps for one `TICK_MS` during each simulated movement tick; the shared lock is not held during that sleep. In weather mode, the current multiplier and any one-shot event adjust the movement units for that tick.

## Round-robin scheduling algorithm

1. Start one non-daemon worker thread for each configured car.
2. Increment the cycle counter and inspect cars in increasing ID order.
3. Skip any car whose status is `FINISHED`.
4. Set the selected car to `RUNNING`, record it as active, increment the turn counter, and signal only its condition.
5. Wait on `turnDone` until that car clears the active-turn state.
6. Render the track and announce the first finisher if one has crossed the line.
7. Repeat until every car has finished or a stop/interruption ends the race; join every managed worker before returning.

The scheduler is the only component that grants turns. `RaceState` rejects movement unless the requesting car is active, and a finished car cannot be granted another turn.

## Shared-state protection

| Shared value | Protection | Update/observation rule |
| --- | --- | --- |
| Each car's position and status | `RaceState.lock` (`ReentrantLock`) | Changed only by `RaceState` methods while the lock is held; renderers and results read immutable snapshots. |
| `activeCarIndex` | `RaceState.lock` | Set before the per-car signal; cleared only when the worker completes its turn. |
| `cycleNumber`, `turnNumber` | `RaceState.lock` | Updated by scheduler-facing state methods and read through lock-protected accessors. |
| `raceFinished`, `raceStopped` | `RaceState.lock` | Set while holding the lock; predicates and worker wakeups observe them under that same lock. |
| `finishOrder` | `RaceState.lock` | A car ID is appended once when the car first reaches/passes the finish line; list reads return copies. |
| `weatherCondition`, `pendingEvents`, `weatherUpdateCount` | `RaceState.lock` | Weather updates apply to the active car (or a selected fallback), preserve one pending event per car until consumed, and signal waiting workers. |
| Per-car start conditions | Associated with `RaceState.lock` | Each worker awaits its own condition in a `while` loop until selected or the race ends. |
| `turnDone` condition | Associated with `RaceState.lock` | The scheduler awaits in a `while` loop while its active car has not completed. |
| `weatherTimer` condition | Associated with `RaceState.lock` | The weather thread awaits a timed interval and exits when the race ends; no polling sleep is used. |

Condition predicates are checked and updated under the same lock used for signaling. `Condition.await()` releases the lock while blocked and reacquires it before returning; `while` loops handle spurious wakeups and prevent lost signals. Movement delay is outside the lock, while each position update reacquires the lock through `RaceState`.

## Shutdown and interruption

An external stop sets the stopped flag, signals all waiting conditions, and interrupts live car/weather workers. An active car completes its turn in a `finally` path; the scheduler joins all managed threads before returning. Scheduler interruption follows the same stop-and-join path and restores the scheduler thread's interrupt status. The JVM shutdown hook requests a stop and waits for thread termination.

## Validation evidence and assumptions

The six required scenarios and their repeatable commands are documented in [test evidence](../test-evidence/README.md). The tests include cyclic ordering, different quanta, early finishers, a 32-car stress race, race termination, thread cleanup, and weather/event behavior.

Defaults are 4 cars, a 100-unit finish line, a 200 ms quantum, deterministic base speed 5 for every car, and weather disabled. With `--weather`, the weather thread updates every 250 ms; clear/rain/fog use multipliers 1.0/0.75/0.5, rounded to the nearest unit with a minimum movement of 1. Each update draws a 10% obstacle chance and a 10% boost chance. At most one event is queued per car until its next movement tick. `--seed` controls the random sequence; timing can affect which active car receives an event, so disable weather when fully deterministic movement is required.