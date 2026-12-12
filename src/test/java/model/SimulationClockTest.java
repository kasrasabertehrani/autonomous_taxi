package model;

import application.SimulationClock;
import application.TickListener;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

public class SimulationClockTest {
    @Test
    void shouldStartAtZeroSimulationTime() {

        SimulationClock clock = new SimulationClock();

        assertEquals(0.0, clock.getCurrentTime());
    }
    @Test
    void shouldAdvanceSimulationTimeWhenTickOccurs() {

        // Arrange
        SimulationClock clock = new SimulationClock();

        // Act
        clock.tick(0.5);

        // Assert
        assertEquals(0.5, clock.getCurrentTime());
    }
    @Test
    void shouldAccumulateTimeAcrossMultipleTicks() {

        // Arrange
        SimulationClock clock = new SimulationClock();

        // Act
        clock.tick(0.5);
        clock.tick(1.0);
        clock.tick(2.0);

        // Assert
        assertEquals(3.5, clock.getCurrentTime());
    }
    @Test
    void shouldNotifyRegisteredListenerWhenTickOccurs() {

        // Arrange
        SimulationClock clock = new SimulationClock();

        TickListener listener = mock(TickListener.class);

        clock.addListener(listener);

        // Act
        clock.tick(0.5);

        // Assert
        verify(listener).tick(0.5);
    }
    @Test
    void shouldNotifyAllRegisteredListeners() {

        // Arrange
        SimulationClock clock = new SimulationClock();

        TickListener first = mock(TickListener.class);
        TickListener second = mock(TickListener.class);

        clock.addListener(first);
        clock.addListener(second);

        // Act
        clock.tick(0.5);

        // Assert
        verify(first).tick(0.5);
        verify(second).tick(0.5);
    }
    @Test
    void shouldNotifyListenerOnEveryTick() {

        // Arrange
        SimulationClock clock = new SimulationClock();

        TickListener listener = mock(TickListener.class);

        clock.addListener(listener);

        // Act
        clock.tick(0.5);
        clock.tick(0.5);
        clock.tick(0.5);

        // Assert
        verify(listener, times(3)).tick(0.5);

        assertEquals(1.5, clock.getCurrentTime());
    }
    @ParameterizedTest
    @ValueSource(doubles = {
            -1.0,
            0.0,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY
    })
    void shouldRejectInvalidTickDuration(double duration) {

        // Arrange
        SimulationClock clock = new SimulationClock();

        TickListener listener = mock(TickListener.class);

        clock.addListener(listener);

        // Act & Assert
        assertThrows(
                IllegalArgumentException.class,
                () -> clock.tick(duration)
        );

        assertEquals(0.0, clock.getCurrentTime());

        verifyNoInteractions(listener);
    }
    @Test
    void shouldRejectDuplicateListenerRegistration() {

        // Arrange
        SimulationClock clock = new SimulationClock();

        TickListener listener = mock(TickListener.class);

        clock.addListener(listener);

        // Act & Assert
        assertThrows(
                IllegalArgumentException.class,
                () -> clock.addListener(listener)
        );

        clock.tick(0.5);

        verify(listener, times(1)).tick(0.5);
    }
}
