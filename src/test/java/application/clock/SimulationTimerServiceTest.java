package application.clock;

import model.time.Timer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SimulationTimerServiceTest {

    private static final double DEADLINE = 10.0;

    private Timer timer;
    private SimulationClock clock;
    private SimulationTimerService timerService;
    private TimerExpirationDispatcher dispatcher;

    @BeforeEach
    void setUp() {

        timer = new Timer(DEADLINE);

        dispatcher = mock(TimerExpirationDispatcher.class);

        when(dispatcher.dispatch()).thenReturn(true);

        timerService = new SimulationTimerService(
                timer,
                dispatcher
        );

        clock = new SimulationClock();
        clock.addListener(timerService);
    }

    @Test
    void shouldInitiallyExposeReadyTimer() {

        assertTrue(timerService.isReady());
        assertFalse(timerService.isRunning());
        assertFalse(timerService.isCompleted());
        assertFalse(timerService.isClosed());
    }

    @Test
    void shouldDelegateStartingTimer() {

        // Act
        boolean started = timerService.startTimer();

        // Assert
        assertTrue(started);
        assertTrue(timer.isRunning());
        assertTrue(timerService.isRunning());
    }

    @Test
    void shouldNotAdvanceReadyTimerWhenClockTicks() {

        // Act
        clock.tick(5.0);

        // Assert
        assertTrue(timerService.isReady());
        assertEquals(0.0, timer.getElapsedTime());

        verifyNoInteractions(dispatcher);
    }

    @Test
    void shouldAdvanceTimerWhenClockTicks() {

        // Arrange
        assertTrue(timerService.startTimer());

        // Act
        clock.tick(2.0);
        clock.tick(3.0);

        // Assert
        assertEquals(5.0, timer.getElapsedTime());
        assertTrue(timerService.isRunning());
        assertFalse(timerService.isCompleted());

        verifyNoInteractions(dispatcher);
    }

    @Test
    void shouldCompleteTimerWhenClockReachesDeadline() {

        // Arrange
        assertTrue(timerService.startTimer());

        // Act
        clock.tick(4.0);
        clock.tick(6.0);

        // Assert
        assertTrue(timerService.isCompleted());
        assertFalse(timerService.isRunning());
    }

    @Test
    void shouldDelegateResettingTimer() {

        // Arrange
        assertTrue(timerService.startTimer());
        clock.tick(DEADLINE);

        // Act
        timerService.resetTimer();

        // Assert
        assertTrue(timerService.isReady());
        assertEquals(0.0, timer.getElapsedTime());
    }

    @Test
    void shouldDelegateClosingTimer() {

        // Arrange
        assertTrue(timerService.startTimer());
        clock.tick(3.0);

        // Act
        timerService.closeTimer();

        // Assert
        assertTrue(timerService.isClosed());
        assertFalse(timerService.isRunning());

        clock.tick(20.0);

        assertEquals(3.0, timer.getElapsedTime());

        verifyNoInteractions(dispatcher);
    }

    @Test
    void shouldSupportMultipleCollectionCycles() {

        // First collection cycle
        assertTrue(timerService.startTimer());

        clock.tick(DEADLINE);

        assertTrue(timerService.isCompleted());

        // Simulate time passing while serving a customer
        clock.tick(100.0);

        assertTrue(timerService.isCompleted());

        // Reset after completing the journey
        timerService.resetTimer();

        assertTrue(timerService.isReady());

        // Wait for another customer
        clock.tick(30.0);

        assertEquals(0.0, timer.getElapsedTime());

        // Second collection cycle
        assertTrue(timerService.startTimer());

        clock.tick(5.0);

        assertTrue(timerService.isRunning());

        clock.tick(5.0);

        assertTrue(timerService.isCompleted());

        verify(dispatcher, times(2)).dispatch();
    }

    @Test
    void shouldNotDispatchBeforeDeadline() {

        // Arrange
        assertTrue(timerService.startTimer());

        // Act
        clock.tick(9.0);

        // Assert
        assertTrue(timerService.isRunning());

        verifyNoInteractions(dispatcher);
    }

    @Test
    void shouldDispatchWhenTimerExpires() {

        // Arrange
        assertTrue(timerService.startTimer());

        // Act
        clock.tick(DEADLINE);

        // Assert
        assertTrue(timerService.isCompleted());

        verify(dispatcher).dispatch();
    }

    @Test
    void shouldDispatchWhenTickExceedsDeadline() {

        // Arrange
        assertTrue(timerService.startTimer());

        // Act
        clock.tick(15.0);

        // Assert
        assertTrue(timerService.isCompleted());

        verify(dispatcher).dispatch();
    }

    @Test
    void shouldNotDispatchExpirationMoreThanOnce() {

        // Arrange
        assertTrue(timerService.startTimer());

        // Act
        clock.tick(DEADLINE);
        clock.tick(1.0);
        clock.tick(5.0);
        clock.tick(20.0);

        // Assert
        assertTrue(timerService.isCompleted());

        verify(dispatcher, times(1)).dispatch();
    }

    @Test
    void shouldNotDispatchWhenTimerIsClosedBeforeDeadline() {

        // Arrange
        assertTrue(timerService.startTimer());

        clock.tick(5.0);

        // Act
        timerService.closeTimer();
        clock.tick(10.0);

        // Assert
        assertTrue(timerService.isClosed());

        verifyNoInteractions(dispatcher);
    }

    @Test
    void shouldDispatchAgainAfterResetAndCompletion() {

        // First cycle
        assertTrue(timerService.startTimer());
        clock.tick(DEADLINE);

        verify(dispatcher, times(1)).dispatch();

        // Second cycle
        timerService.resetTimer();

        assertTrue(timerService.startTimer());
        clock.tick(DEADLINE);

        // Assert
        verify(dispatcher, times(2)).dispatch();
    }

    @Test
    void shouldRetryUnsuccessfulExpirationDispatch() {

        // Arrange
        when(dispatcher.dispatch())
                .thenReturn(false, false, true);

        assertTrue(timerService.startTimer());

        // First attempt fails
        clock.tick(DEADLINE);

        assertTrue(timerService.isCompleted());

        verify(dispatcher, times(1)).dispatch();

        // Second attempt fails
        clock.tick(1.0);

        verify(dispatcher, times(2)).dispatch();

        // Third attempt succeeds
        clock.tick(1.0);

        verify(dispatcher, times(3)).dispatch();

        // No further notifications
        clock.tick(1.0);
        clock.tick(1.0);

        verify(dispatcher, times(3)).dispatch();
    }

    @Test
    void shouldDiscardPendingNotificationWhenReset() {

        // Arrange
        when(dispatcher.dispatch()).thenReturn(false);

        assertTrue(timerService.startTimer());

        clock.tick(DEADLINE);

        verify(dispatcher, times(1)).dispatch();

        // Act
        timerService.resetTimer();

        clock.tick(5.0);

        // Assert
        assertTrue(timerService.isReady());

        verify(dispatcher, times(1)).dispatch();
    }

    @Test
    void shouldDiscardPendingNotificationAndSupportNewCycle() {

        // Arrange
        when(dispatcher.dispatch())
                .thenReturn(false, true);

        assertTrue(timerService.startTimer());

        clock.tick(DEADLINE);

        verify(dispatcher, times(1)).dispatch();

        // Reset previous collection cycle
        timerService.resetTimer();

        // Start another collection cycle
        assertTrue(timerService.startTimer());

        clock.tick(5.0);

        verify(dispatcher, times(1)).dispatch();

        // Complete second collection cycle
        clock.tick(5.0);

        verify(dispatcher, times(2)).dispatch();

        clock.tick(1.0);

        verify(dispatcher, times(2)).dispatch();
    }
}