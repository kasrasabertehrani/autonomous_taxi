package model;

import model.taxi.Movement;
import model.taxi.Taxi;
import model.taxi.TaxiPositionSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TaxiPositionSnapshotTest {

    private static final long A = 101L;
    private static final long B = 102L;

    private Taxi taxi;

    @BeforeEach
    void setUp() {
        taxi = new Taxi(A, 10.0);
    }

    @Test
    void shouldCaptureStationaryTaxiPosition() {

        // Act
        TaxiPositionSnapshot snapshot =
                taxi.getPositionSnapshot();

        // Assert
        assertEquals(A, snapshot.currentNodeId());
        assertTrue(snapshot.activeMovement().isEmpty());
    }

    @Test
    void shouldCaptureTaxiPositionDuringMovement() {

        // Arrange
        taxi.startMovement(
                new Movement(A, B, 50.0, 0.0)
        );

        taxi.advanceMovement(2.0);

        // Act
        TaxiPositionSnapshot snapshot =
                taxi.getPositionSnapshot();

        // Assert
        assertEquals(A, snapshot.currentNodeId());

        Movement movement = snapshot.activeMovement()
                .orElseThrow();

        assertEquals(A, movement.fromNodeId());
        assertEquals(B, movement.toNodeId());
        assertEquals(20.0, movement.distanceTravelled());
    }

    @Test
    void shouldCaptureTaxiPositionAfterArrival() {

        // Arrange
        taxi.startMovement(
                new Movement(A, B, 50.0, 0.0)
        );

        taxi.advanceMovement(5.0);

        // Act
        TaxiPositionSnapshot snapshot =
                taxi.getPositionSnapshot();

        // Assert
        assertEquals(B, snapshot.currentNodeId());
        assertTrue(snapshot.activeMovement().isEmpty());
    }

    @Test
    void shouldPreserveSnapshotWhenTaxiContinuesMoving() {

        // Arrange
        taxi.startMovement(
                new Movement(A, B, 50.0, 0.0)
        );

        taxi.advanceMovement(2.0);

        TaxiPositionSnapshot original =
                taxi.getPositionSnapshot();

        // Act
        taxi.advanceMovement(3.0);

        TaxiPositionSnapshot updated =
                taxi.getPositionSnapshot();

        // Assert
        assertEquals(A, original.currentNodeId());

        assertEquals(
                20.0,
                original.activeMovement()
                        .orElseThrow()
                        .distanceTravelled()
        );

        assertEquals(B, updated.currentNodeId());
        assertTrue(updated.activeMovement().isEmpty());
    }
}
