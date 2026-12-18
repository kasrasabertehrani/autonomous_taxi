package infra.scheduler;

import application.clock.SimulationClock;

import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public class SimulationScheduler implements AutoCloseable {

    private final SimulationClock clock;

    private final long intervalMillis;

    private final double elapsedSeconds;

    private final ScheduledExecutorService executor;

    private ScheduledFuture<?> scheduledTask;

    private boolean closed;

    public SimulationScheduler(
            SimulationClock clock,
            long intervalMillis
    ) {
        this(
                clock,
                intervalMillis,
                Executors.newSingleThreadScheduledExecutor()
        );
    }

    public SimulationScheduler(
            SimulationClock clock,
            long intervalMillis,
            ScheduledExecutorService executor
    ) {

        if (intervalMillis <= 0) {
            throw new IllegalArgumentException(
                    "Invalid scheduling interval"
            );
        }

        this.clock = Objects.requireNonNull(clock);

        this.executor = Objects.requireNonNull(executor);

        this.intervalMillis = intervalMillis;

        this.elapsedSeconds = intervalMillis / 1000.0;
    }

    public synchronized void start() {

        if (closed) {
            throw new IllegalStateException(
                    "Scheduler is closed"
            );
        }

        if (scheduledTask != null) {
            throw new IllegalStateException(
                    "Scheduler already started"
            );
        }

        scheduledTask = executor.scheduleAtFixedRate(
                () -> clock.tick(elapsedSeconds),
                intervalMillis,
                intervalMillis,
                TimeUnit.MILLISECONDS
        );
    }

    @Override
    public synchronized void close() {

        if (closed) {
            return;
        }

        closed = true;

        if (scheduledTask != null) {
            scheduledTask.cancel(false);
        }

        executor.shutdown();
    }
}
