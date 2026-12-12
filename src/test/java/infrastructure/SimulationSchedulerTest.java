package infrastructure;

import application.SimulationClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SimulationSchedulerTest {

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

    @Test
    void shouldScheduleClockTicksWhenStarted() {

        // Arrange
        SimulationScheduler scheduler = new SimulationScheduler(clock, 50, executor);

        // Act
        scheduler.start();

        // Assert
        verify(executor).scheduleAtFixedRate(
                any(Runnable.class),
                eq(50L),
                eq(50L),
                eq(TimeUnit.MILLISECONDS)
        );
    }
    @Test
    void shouldAdvanceClockByConfiguredInterval() {

        // Arrange
        SimulationScheduler scheduler =
                new SimulationScheduler(clock, 50, executor);

        scheduler.start();

        ArgumentCaptor<Runnable> taskCaptor =
                ArgumentCaptor.forClass(Runnable.class);

        verify(executor).scheduleAtFixedRate(
                taskCaptor.capture(),
                eq(50L),
                eq(50L),
                eq(TimeUnit.MILLISECONDS)
        );

        Runnable task = taskCaptor.getValue();

        // Act
        task.run();

        // Assert
        assertEquals(
                0.05,
                clock.getCurrentTime(),
                0.000001
        );
    }
    @Test
    void shouldAdvanceClockOnEveryScheduledExecution() {

        // Arrange
        SimulationScheduler scheduler =
                new SimulationScheduler(clock, 50, executor);

        scheduler.start();

        ArgumentCaptor<Runnable> taskCaptor =
                ArgumentCaptor.forClass(Runnable.class);

        verify(executor).scheduleAtFixedRate(
                taskCaptor.capture(),
                eq(50L),
                eq(50L),
                eq(TimeUnit.MILLISECONDS)
        );

        Runnable task = taskCaptor.getValue();

        // Act
        task.run();
        task.run();
        task.run();

        // Assert
        assertEquals(
                0.15,
                clock.getCurrentTime(),
                0.000001
        );
    }
    @Test
    void shouldRejectInvalidSchedulingInterval() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new SimulationScheduler(
                        clock, 0, executor
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new SimulationScheduler(
                        clock, -50, executor
                )
        );

        verifyNoInteractions(executor);
    }
    @Test
    void shouldRejectStartingSchedulerTwice() {

        // Arrange
        SimulationScheduler scheduler =
                new SimulationScheduler(clock, 50, executor);

        scheduler.start();

        // Act & Assert
        assertThrows(
                IllegalStateException.class,
                scheduler::start
        );

        verify(executor, times(1)).scheduleAtFixedRate(
                any(Runnable.class),
                eq(50L),
                eq(50L),
                eq(TimeUnit.MILLISECONDS)
        );
    }
    @Test
    void shouldCancelScheduledTaskAndShutdownExecutor() {

        // Arrange
        SimulationScheduler scheduler =
                new SimulationScheduler(clock, 50, executor);

        scheduler.start();

        // Act
        scheduler.close();

        // Assert
        verify(scheduledTask).cancel(false);

        verify(executor).shutdown();
    }
    @Test
    void shouldRejectStartingClosedScheduler() {

        // Arrange
        SimulationScheduler scheduler =
                new SimulationScheduler(clock, 50, executor);

        scheduler.close();

        // Act & Assert
        assertThrows(
                IllegalStateException.class,
                scheduler::start
        );

        verify(executor, never()).scheduleAtFixedRate(
                any(Runnable.class),
                anyLong(),
                anyLong(),
                any(TimeUnit.class)
        );
    }
    @Test
    void shouldAllowClosingSchedulerMultipleTimes() {

        // Arrange
        SimulationScheduler scheduler =
                new SimulationScheduler(clock, 50, executor);

        scheduler.start();

        // Act
        scheduler.close();
        scheduler.close();

        // Assert
        verify(scheduledTask, times(1)).cancel(false);

        verify(executor, times(1)).shutdown();
    }
}
