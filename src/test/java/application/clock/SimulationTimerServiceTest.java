package application.clock;

import model.time.Timer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SimulationTimerServiceTest {

    private static final double DEADLINE = 10.0;

    private Timer timer;
    private SimulationClock clock;
    private SimulationTimerService timerService;

    @BeforeEach
    void setUp() {

        timer = new Timer(DEADLINE);

        timerService = new SimulationTimerService(timer);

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
    }
}