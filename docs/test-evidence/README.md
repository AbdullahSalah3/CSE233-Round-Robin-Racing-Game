# Test evidence

Run the six required scenarios from the project root on Windows with:

```powershell
& .\docs\test-evidence\run-required-cases.ps1
```

The script runs each case as an individual Maven Wrapper test selection and stops on the first failure.

| Requirement | Test | Verified behavior |
| --- | --- | --- |
| Normal race | `racing.scheduler.RoundRobinSchedulerTest#schedulesCarsInCyclicOrderAndJoinsWorkers` | Three cars receive turns in cyclic order and the race completes. |
| Different quantum | `racing.worker.CarWorkerTest#progressPerTurnChangesWithQuantum` | A 300 ms quantum advances three times as far as a 100 ms quantum at the same speed. |
| Early finisher | `racing.scheduler.RoundRobinSchedulerTest#skipsEarlyFinisherInLaterCycles` | A finished car is absent from subsequent cycles. |
| Concurrent access | `racing.integration.RaceConcurrencyStressTest#manyCarsCompleteTinyQuantumTurnsWithoutLostUpdatesOrWorkerFailures` | 32 cars finish a 100 ms quantum race at the expected positions, without worker failures. |
| Termination | `racing.scheduler.RoundRobinSchedulerTest#stopsSchedulingWhenEveryCarHasFinished` | Scheduling ends immediately after all three cars finish. |
| Thread cleanup | `racing.integration.SafeShutdownTest#externalStopReleasesWorkersAndTerminatesScheduler` | Early stop releases and joins all worker threads. |

## Recorded run

- Date: 2026-12-16.
- Required-case script: all six selected tests passed; each reported 1 test, 0 failures, 0 errors, and 0 skipped.
- Full suite: `mvnw.cmd test` completed successfully; Surefire reported 38 tests, 0 failures, 0 errors, and 0 skipped.
- Weather bonus: 5 `racing.bonus.WeatherThreadTest` cases verify speed multipliers, one-shot obstacles/boosts, opt-in behavior, track display, and scheduler cleanup.
- Weather smoke run: `java -cp target/classes racing.app.Main --cars 3 --distance 15 --quantum-ms 300 --speeds 3,4,5 --weather --seed 42` exited successfully, showed changing weather, and finished all three cars.