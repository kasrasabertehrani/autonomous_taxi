
package model;

import application.SimulationClock;
import application.TickListener;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.InOrder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SimulationClockTest {

    private SimulationClock clock;

    @BeforeEach
    void setUp() {
        clock = new SimulationClock();
    }

    @Test
    void shouldStartAtZeroSimulationTime() {

        assertEquals(0.0, clock.getCurrentTime());
    }

    @Test
    void shouldAccumulateTimeAcrossMultipleTicks() {

        // Act & Assert
        clock.tick(0.5);
        assertEquals(0.5, clock.getCurrentTime());

        clock.tick(1.0);
        assertEquals(1.5, clock.getCurrentTime());

        clock.tick(2.0);
        assertEquals(3.5, clock.getCurrentTime());
    }

    @Test
    void shouldNotifyAllRegisteredListenersOnEveryTick() {

        // Arrange
        TickListener first = mock(TickListener.class);
        TickListener second = mock(TickListener.class);

        clock.addListener(first);
        clock.addListener(second);

        // Act
        clock.tick(0.5);
        clock.tick(1.0);
        clock.tick(2.0);

        // Assert
        InOrder firstNotifications = inOrder(first);

        firstNotifications.verify(first).tick(0.5);
        firstNotifications.verify(first).tick(1.0);
        firstNotifications.verify(first).tick(2.0);

        InOrder secondNotifications = inOrder(second);

        secondNotifications.verify(second).tick(0.5);
        secondNotifications.verify(second).tick(1.0);
        secondNotifications.verify(second).tick(2.0);

        verifyNoMoreInteractions(first, second);

        assertEquals(3.5, clock.getCurrentTime());
    }

    @ParameterizedTest
    @ValueSource(doubles = {
            -1.0,
            0.0,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY
    })
    void shouldRejectInvalidTickWithoutChangingState(
            double duration
    ) {

        // Arrange
        clock.tick(1.0);

        TickListener listener = mock(TickListener.class);

        clock.addListener(listener);

        // Act & Assert
        assertThrows(
                IllegalArgumentException.class,
                () -> clock.tick(duration)
        );

        assertEquals(1.0, clock.getCurrentTime());

        verifyNoInteractions(listener);
    }

    @Test
    void shouldRejectDuplicateListenerRegistration() {

        // Arrange
        TickListener listener = mock(TickListener.class);

        clock.addListener(listener);

        // Act & Assert
        assertThrows(
                IllegalArgumentException.class,
                () -> clock.addListener(listener)
        );

        clock.tick(0.5);

        verify(listener).tick(0.5);
        verifyNoMoreInteractions(listener);

        assertEquals(0.5, clock.getCurrentTime());
    }

    @Test
    void shouldRejectNullListenerRegistration() {

        // Act & Assert
        assertThrows(
                NullPointerException.class,
                () -> clock.addListener(null)
        );

        clock.tick(0.5);

        assertEquals(0.5, clock.getCurrentTime());
    }
}
