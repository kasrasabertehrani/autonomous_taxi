package model;

import model.taxi.Movement;
import model.taxi.Taxi;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TaxiMovementTest {

    private static final long A = 101L;
    private static final long B = 102L;
    private static final long C = 103L;

    @Test
    void shouldRejectNullMovement() {

        // Arrange
        Taxi taxi = new Taxi(A);

        // Act
        boolean result = taxi.startMovement(null);

        // Assert
        assertFalse(result);
        assertFalse(taxi.isMoving());
    }

    @Test
    void shouldRejectMovementFromDifferentNode() {

        // Arrange
        Taxi taxi = new Taxi(A);

        Movement movement = new Movement(
                B, C, 50.0, 0.0
        );

        // Act
        boolean result = taxi.startMovement(movement);

        // Assert
        assertFalse(result);
        assertFalse(taxi.isMoving());
        assertEquals(A, taxi.getCurrentNode());
    }

    @Test
    void shouldRejectMovementWithExistingProgress() {

        // Arrange
        Taxi taxi = new Taxi(A);

        Movement movement = new Movement(
                A, B, 50.0, 10.0
        );

        // Act
        boolean result = taxi.startMovement(movement);

        // Assert
        assertFalse(result);
        assertFalse(taxi.isMoving());
    }

    @Test
    void shouldNotReplaceExistingMovement() {

        // Arrange
        Taxi taxi = new Taxi(A);

        Movement original = new Movement(
                A, B, 50.0, 0.0
        );

        Movement replacement = new Movement(
                A, C, 30.0, 0.0
        );

        assertTrue(taxi.startMovement(original));

        // Act
        boolean result = taxi.startMovement(replacement);

        // Assert
        assertFalse(result);

        assertEquals(
                original,
                taxi.getActiveMovement().orElseThrow()
        );
    }
    @Test
    void shouldAdvanceMovementBasedOnSpeedAndElapsedTime() {

        // Arrange
        Taxi taxi = new Taxi(A, 10.0);

        taxi.startMovement(
                new Movement(A, B, 50.0, 0.0)
        );

        // Act
        taxi.advanceMovement(2.0);

        // Assert
        Movement movement = taxi.getActiveMovement()
                .orElseThrow();

        assertEquals(20.0, movement.distanceTravelled());
        assertEquals(A, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());
    }
    @Test
    void shouldAccumulateProgressAcrossMultipleUpdates() {

        // Arrange
        Taxi taxi = new Taxi(A, 10.0);

        taxi.startMovement(
                new Movement(A, B, 50.0, 0.0)
        );

        // Act
        taxi.advanceMovement(1.0);
        taxi.advanceMovement(2.0);

        // Assert
        Movement movement = taxi.getActiveMovement()
                .orElseThrow();

        assertEquals(30.0, movement.distanceTravelled());
        assertEquals(A, taxi.getCurrentNode());
    }
    @Test
    void shouldUpdateCurrentNodeWhenMovementCompletes() {

        // Arrange
        Taxi taxi = new Taxi(A, 10.0);

        taxi.startMovement(
                new Movement(A, B, 50.0, 0.0)
        );

        // Act
        boolean completed = taxi.advanceMovement(5.0);

        // Assert
        assertTrue(completed);
        assertEquals(B, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
    }
    @Test
    void shouldCompleteMovementWhenAdvancementExceedsRemainingDistance() {

        // Arrange
        Taxi taxi = new Taxi(A, 10.0);

        taxi.startMovement(
                new Movement(A, B, 50.0, 0.0)
        );

        // Act
        boolean completed = taxi.advanceMovement(6.0);

        // Assert
        assertTrue(completed);
        assertEquals(B, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
    }
    @Test
    void shouldNotAdvanceWhenThereIsNoActiveMovement() {

        // Arrange
        Taxi taxi = new Taxi(A, 10.0);

        // Act
        boolean completed = taxi.advanceMovement(2.0);

        // Assert
        assertFalse(completed);
        assertEquals(A, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
    }
    @Test
    void shouldReportCompletionOnlyOnce() {

        // Arrange
        Taxi taxi = new Taxi(A, 10.0);

        taxi.startMovement(
                new Movement(A, B, 50.0, 0.0)
        );

        // Act & Assert
        assertFalse(taxi.advanceMovement(2.0));

        assertTrue(taxi.advanceMovement(3.0));

        assertFalse(taxi.advanceMovement(1.0));
    }
    @Test
    void shouldAllowNewMovementAfterPreviousMovementCompletes() {

        // Arrange
        Taxi taxi = new Taxi(A, 10.0);

        taxi.startMovement(
                new Movement(A, B, 50.0, 0.0)
        );

        taxi.advanceMovement(5.0);

        // Act
        boolean started = taxi.startMovement(
                new Movement(B, C, 30.0, 0.0)
        );

        // Assert
        assertTrue(started);
        assertEquals(B, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());

        assertEquals(
                0.0,
                taxi.getActiveMovement()
                        .orElseThrow()
                        .distanceTravelled()
        );
    }
    @Test
    void shouldMaintainIndependentPositionsForDifferentTaxis() {

        // Arrange
        Taxi firstTaxi = new Taxi(A, 10.0);
        Taxi secondTaxi = new Taxi(C, 10.0);

        // Act
        assertTrue(firstTaxi.startMovement(
                new Movement(A, B, 50.0, 0.0)
        ));

        assertTrue(firstTaxi.advanceMovement(5.0));

        // Assert
        assertEquals(B, firstTaxi.getCurrentNode());
        assertEquals(C, secondTaxi.getCurrentNode());

        assertFalse(firstTaxi.isMoving());
        assertFalse(secondTaxi.isMoving());

        assertTrue(secondTaxi.getActiveMovement().isEmpty());
    }

}
