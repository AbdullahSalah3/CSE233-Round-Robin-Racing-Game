$ErrorActionPreference = 'Stop'

$projectRoot = Resolve-Path (Join-Path $PSScriptRoot '..\..')
$testCases = @(
    'racing.scheduler.RoundRobinSchedulerTest#schedulesCarsInCyclicOrderAndJoinsWorkers',
    'racing.worker.CarWorkerTest#progressPerTurnChangesWithQuantum',
    'racing.scheduler.RoundRobinSchedulerTest#skipsEarlyFinisherInLaterCycles',
    'racing.integration.RaceConcurrencyStressTest#manyCarsCompleteTinyQuantumTurnsWithoutLostUpdatesOrWorkerFailures',
    'racing.scheduler.RoundRobinSchedulerTest#stopsSchedulingWhenEveryCarHasFinished',
    'racing.integration.SafeShutdownTest#externalStopReleasesWorkersAndTerminatesScheduler'
)

Push-Location $projectRoot
try {
    foreach ($testCase in $testCases) {
        Write-Output "Running required test case: $testCase"
        & .\mvnw.cmd "-Dtest=$testCase" 'test'
        if ($LASTEXITCODE -ne 0) {
            exit $LASTEXITCODE
        }
    }
} finally {
    Pop-Location
}