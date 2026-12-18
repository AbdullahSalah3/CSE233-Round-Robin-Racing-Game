package racing.app;

import racing.config.RaceConfig;
import racing.scheduler.RoundRobinScheduler;
import racing.state.RaceState;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        RaceConfig config;
        try {
            config = RaceConfig.parse(args);
        } catch (IllegalArgumentException exception) {
            System.err.println("Invalid race configuration: " + exception.getMessage());
            System.err.println("Usage: java -cp target/classes racing.Main [--cars N] [--distance N] "
                    + "[--quantum-ms MS] [--speeds S1,S2,...]");
            System.exit(2);
            return;
        }

        System.out.print(config.formatForConsole());
        RoundRobinScheduler scheduler = new RoundRobinScheduler(new RaceState(config));
        Thread shutdownHook = new Thread(scheduler::stopAndWait, "race-shutdown");
        Runtime.getRuntime().addShutdownHook(shutdownHook);
        try {
            scheduler.run();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            System.err.println("Race interrupted; car threads have been stopped.");
        } finally {
            try {
                Runtime.getRuntime().removeShutdownHook(shutdownHook);
            } catch (IllegalStateException ignored) {
                // The JVM is already shutting down and is executing this hook.
            }
        }
    }
}