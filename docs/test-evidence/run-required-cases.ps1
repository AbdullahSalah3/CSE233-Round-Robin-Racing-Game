$ErrorActionPreference = 'Stop'

$projectRoot = Resolve-Path (Join-Path $PSScriptRoot '..\..')
$testCases = @(
    'RoundRobinSchedulerTest#schedulesCarsInCyclicOrderAndJoinsWorkers',
    'CarWorkerTest#progressPerTurnChangesWithQuantum',
    'RoundRobinSchedulerTest#skipsEarlyFinisherInLaterCycles',
    'RaceConcurrencyStressTest#manyCarsCompleteTinyQuantumTurnsWithoutLostUpdatesOrWorkerFailures',
    'RoundRobinSchedulerTest#stopsSchedulingWhenEveryCarHasFinished',
    'SafeShutdownTest#externalStopReleasesWorkersAndTerminatesScheduler'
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