package model;

import model.taxi.Movement;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class MovementTest {
    @Test
    void shouldAdvanceMovementBySpecifiedDistance() {

        // Arrange
        Movement movement = new Movement(
                101L, 102L, 50.0, 0.0
        );

        // Act
        Movement updated = movement.advance(20.0);

        // Assert
        assertEquals(20.0, updated.distanceTravelled());
        assertEquals(50.0, updated.totalDistance());
        assertEquals(101L, updated.fromNodeId());
        assertEquals(102L, updated.toNodeId());
    }
    @Test
    void shouldNotModifyOriginalMovementWhenAdvanced() {

        // Arrange
        Movement original = new Movement(
                101L, 102L, 50.0, 0.0
        );

        // Act
        Movement updated = original.advance(20.0);

        // Assert
        assertEquals(0.0, original.distanceTravelled());
        assertEquals(20.0, updated.distanceTravelled());
        assertNotSame(original, updated);
    }
    @Test
    void shouldNotAdvanceBeyondTotalDistance() {

        // Arrange
        Movement movement = new Movement(
                101L, 102L, 50.0, 40.0
        );

        // Act
        Movement updated = movement.advance(20.0);

        // Assert
        assertEquals(50.0, updated.distanceTravelled());
    }
    @Test
    void shouldNotBeCompletedBeforeReachingTotalDistance() {

        Movement movement = new Movement(
                101L, 102L, 50.0, 20.0
        );

        assertFalse(movement.isCompleted());
    }
    @Test
    void shouldBeCompletedWhenReachingTotalDistance() {

        Movement movement = new Movement(
                101L, 102L, 50.0, 50.0
        );

        assertTrue(movement.isCompleted());
    }
    @Test
    void shouldCalculateMovementProgress() {

        Movement movement = new Movement(
                101L, 102L, 50.0, 20.0
        );

        assertEquals(0.4, movement.progress(), 0.000001);
    }
}
