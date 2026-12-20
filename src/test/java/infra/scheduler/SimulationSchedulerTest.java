package infra.scheduler;

import application.clock.SimulationClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SimulationSchedulerTest {

    private static final long INTERVAL = 50L;
    private static final double DELTA = 0.000001;

    private SimulationClock clock;
    private ScheduledExecutorService executor;
    private ScheduledFuture<?> scheduledTask;

    @BeforeEach
    void setUp() {
        clock = new SimulationClock();
        executor = mock(ScheduledExecutorService.class);
        scheduledTask = mock(ScheduledFuture.class);

        doReturn(scheduledTask)
                .when(executor)
                .scheduleAtFixedRate(
                        any(Runnable.class),
                        anyLong(),
                        anyLong(),
                        any(TimeUnit.class)
                );
    }

    @ParameterizedTest
    @CsvSource({"50, 0.05", "125, 0.125"})
    void shouldScheduleAndAdvanceClockAtConfiguredInterval(
            long intervalMillis, double elapsedSeconds
    ) {
        SimulationScheduler scheduler =
                new SimulationScheduler(clock, intervalMillis, executor);

        scheduler.start();

        ArgumentCaptor<Runnable> taskCaptor =
                ArgumentCaptor.forClass(Runnable.class);

        verify(executor).scheduleAtFixedRate(
                taskCaptor.capture(),
                eq(intervalMillis),
                eq(intervalMillis),
                eq(TimeUnit.MILLISECONDS)
        );

        Runnable task = taskCaptor.getValue();
        assertEquals(0.0, clock.getCurrentTime(), DELTA);

        for (int execution = 1; execution <= 3; execution++) {
            task.run();
            assertEquals(
                    execution * elapsedSeconds,
                    clock.getCurrentTime(),
                    DELTA
            );
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {0L, -50L})
    void shouldRejectInvalidSchedulingInterval(long intervalMillis) {
        assertThrows(
                IllegalArgumentException.class,
                () -> new SimulationScheduler(clock, intervalMillis, executor)
        );

        verifyNoInteractions(executor);
    }

    @Test
    void shouldRejectStartingSchedulerTwice() {
        SimulationScheduler scheduler =
                new SimulationScheduler(clock, INTERVAL, executor);

        scheduler.start();

        assertThrows(IllegalStateException.class, scheduler::start);

        verify(executor, times(1)).scheduleAtFixedRate(
                any(Runnable.class),
                anyLong(),
                anyLong(),
                any(TimeUnit.class)
        );
    }

    @Test
    void shouldCancelScheduledTaskAndShutdownExecutorOnlyOnce() {
        SimulationScheduler scheduler =
                new SimulationScheduler(clock, INTERVAL, executor);

        scheduler.start();
        scheduler.close();

        verify(scheduledTask).cancel(false);
        verify(executor).shutdown();

        scheduler.close();

        verify(scheduledTask, times(1)).cancel(anyBoolean());
        verify(executor, times(1)).shutdown();
    }

    @Test
    void shouldRejectStartingClosedScheduler() {
        SimulationScheduler scheduler =
                new SimulationScheduler(clock, INTERVAL, executor);

        scheduler.close();

        assertThrows(IllegalStateException.class, scheduler::start);

        verify(executor).shutdown();
        verify(executor, never()).scheduleAtFixedRate(
                any(Runnable.class),
                anyLong(),
                anyLong(),
                any(TimeUnit.class)
        );
        verifyNoInteractions(scheduledTask);
    }
}
