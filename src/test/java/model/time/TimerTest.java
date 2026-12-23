package model.time;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TimerTest {

    private static final double DEADLINE = 10.0;

    private Timer timer;

    @BeforeEach
    void setUp() {
        timer = new Timer(DEADLINE);
    }

    @Test
    void shouldRejectInvalidDeadline() {

        assertThrows(IllegalArgumentException.class,
                () -> new Timer(0.0));

        assertThrows(IllegalArgumentException.class,
                () -> new Timer(-5.0));

        assertThrows(IllegalArgumentException.class,
                () -> new Timer(Double.NaN));

        assertThrows(IllegalArgumentException.class,
                () -> new Timer(Double.POSITIVE_INFINITY));
    }

    @Test
    void shouldInitiallyBeReady() {

        assertTrue(timer.isReady());
        assertFalse(timer.isRunning());
        assertFalse(timer.isCompleted());
        assertFalse(timer.isClosed());

        assertEquals(0.0, timer.getElapsedTime());
        assertEquals(DEADLINE, timer.getDeadline());
    }

    @Test
    void shouldStartWhenReady() {

        // Act
        boolean started = timer.start();

        // Assert
        assertTrue(started);
        assertTrue(timer.isRunning());
        assertFalse(timer.isReady());
        assertFalse(timer.isCompleted());
        assertFalse(timer.isClosed());
    }

    @Test
    void shouldRejectStartingWhenAlreadyRunning() {

        // Arrange
        assertTrue(timer.start());
        timer.advanceTime(3.0);

        // Act
        boolean started = timer.start();

        // Assert
        assertFalse(started);
        assertTrue(timer.isRunning());
        assertEquals(3.0, timer.getElapsedTime());
    }

    @Test
    void shouldNotAdvanceBeforeStarting() {

        // Act
        boolean completed = timer.advanceTime(5.0);

        // Assert
        assertFalse(completed);
        assertTrue(timer.isReady());
        assertEquals(0.0, timer.getElapsedTime());
    }

    @Test
    void shouldAccumulateElapsedTimeWhileRunning() {

        // Arrange
        assertTrue(timer.start());

        // Act
        assertFalse(timer.advanceTime(2.0));
        assertFalse(timer.advanceTime(3.0));

        // Assert
        assertEquals(5.0, timer.getElapsedTime());
        assertTrue(timer.isRunning());
        assertFalse(timer.isCompleted());
    }

    @Test
    void shouldCompleteWhenDeadlineIsReached() {

        // Arrange
        assertTrue(timer.start());

        // Act
        assertFalse(timer.advanceTime(4.0));
        assertTrue(timer.advanceTime(6.0));

        // Assert
        assertTrue(timer.isCompleted());
        assertFalse(timer.isRunning());
        assertFalse(timer.isReady());
        assertFalse(timer.isClosed());

        assertEquals(DEADLINE, timer.getElapsedTime());
    }

    @Test
    void shouldCompleteWhenElapsedTimeExceedsDeadline() {

        // Arrange
        assertTrue(timer.start());

        // Act
        boolean completed = timer.advanceTime(15.0);

        // Assert
        assertTrue(completed);
        assertTrue(timer.isCompleted());
        assertEquals(DEADLINE, timer.getElapsedTime());
    }

    @Test
    void shouldReportCompletionOnlyOnce() {

        // Arrange
        assertTrue(timer.start());

        // Act and Assert
        assertTrue(timer.advanceTime(10.0));

        assertFalse(timer.advanceTime(2.0));
        assertFalse(timer.advanceTime(3.0));

        assertTrue(timer.isCompleted());
        assertEquals(DEADLINE, timer.getElapsedTime());
    }

    @Test
    void shouldRejectStartingCompletedTimerWithoutReset() {

        // Arrange
        assertTrue(timer.start());
        assertTrue(timer.advanceTime(DEADLINE));

        // Act
        boolean started = timer.start();

        // Assert
        assertFalse(started);
        assertTrue(timer.isCompleted());
    }

    @Test
    void shouldCloseRunningTimerBeforeDeadline() {

        // Arrange
        assertTrue(timer.start());
        timer.advanceTime(3.0);

        // Act
        timer.close();

        // Assert
        assertTrue(timer.isClosed());
        assertFalse(timer.isRunning());
        assertFalse(timer.isCompleted());
        assertEquals(3.0, timer.getElapsedTime());
    }

    @Test
    void shouldCloseReadyTimer() {

        // Act
        timer.close();

        // Assert
        assertTrue(timer.isClosed());
        assertFalse(timer.isReady());
        assertEquals(0.0, timer.getElapsedTime());
    }

    @Test
    void shouldNotAdvanceClosedTimer() {

        // Arrange
        assertTrue(timer.start());
        timer.advanceTime(3.0);
        timer.close();

        // Act
        boolean completed = timer.advanceTime(20.0);

        // Assert
        assertFalse(completed);
        assertTrue(timer.isClosed());
        assertEquals(3.0, timer.getElapsedTime());
    }

    @Test
    void shouldRejectStartingClosedTimerWithoutReset() {

        // Arrange
        timer.close();

        // Act
        boolean started = timer.start();

        // Assert
        assertFalse(started);
        assertTrue(timer.isClosed());
    }

    @Test
    void shouldPreserveCompletedStateWhenClosedAfterExpiration() {

        // Arrange
        assertTrue(timer.start());
        assertTrue(timer.advanceTime(DEADLINE));

        // Act
        timer.close();

        // Assert
        assertTrue(timer.isCompleted());
        assertFalse(timer.isClosed());
    }

    @Test
    void shouldResetRunningTimer() {

        // Arrange
        assertTrue(timer.start());
        timer.advanceTime(5.0);

        // Act
        timer.reset();

        // Assert
        assertTrue(timer.isReady());
        assertFalse(timer.isRunning());
        assertEquals(0.0, timer.getElapsedTime());
    }

    @Test
    void shouldResetCompletedTimerAndAllowAnotherCycle() {

        // Arrange
        assertTrue(timer.start());
        assertTrue(timer.advanceTime(DEADLINE));

        // Act
        timer.reset();

        // Assert
        assertTrue(timer.isReady());
        assertFalse(timer.isCompleted());
        assertEquals(0.0, timer.getElapsedTime());

        assertTrue(timer.start());
        assertTrue(timer.advanceTime(DEADLINE));
        assertTrue(timer.isCompleted());
    }

    @Test
    void shouldResetClosedTimer() {

        // Arrange
        assertTrue(timer.start());
        timer.advanceTime(3.0);
        timer.close();

        // Act
        timer.reset();

        // Assert
        assertTrue(timer.isReady());
        assertFalse(timer.isClosed());
        assertEquals(0.0, timer.getElapsedTime());
        assertTrue(timer.start());
    }

    @Test
    void shouldRejectInvalidElapsedTime() {

        // Arrange
        assertTrue(timer.start());

        // Act and Assert
        assertThrows(IllegalArgumentException.class,
                () -> timer.advanceTime(-1.0));

        assertThrows(IllegalArgumentException.class,
                () -> timer.advanceTime(Double.NaN));

        assertThrows(IllegalArgumentException.class,
                () -> timer.advanceTime(
                        Double.POSITIVE_INFINITY
                ));

        assertTrue(timer.isRunning());
        assertEquals(0.0, timer.getElapsedTime());
    }

    @Test
    void shouldAcceptZeroElapsedTimeWithoutProgressing() {

        // Arrange
        assertTrue(timer.start());

        // Act
        boolean completed = timer.advanceTime(0.0);

        // Assert
        assertFalse(completed);
        assertTrue(timer.isRunning());
        assertEquals(0.0, timer.getElapsedTime());
    }
}