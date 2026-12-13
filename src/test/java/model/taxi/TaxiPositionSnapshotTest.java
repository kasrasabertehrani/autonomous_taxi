package model;

import model.taxi.Movement;
import model.taxi.Taxi;
import model.taxi.TaxiPositionSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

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
        assertEquals(
                new TaxiPositionSnapshot(
                        A,
                        Optional.empty()
                ),
                snapshot
        );
    }

    @Test
    void shouldCaptureMovementWithoutModifyingPreviousSnapshot() {

        // Arrange
        assertTrue(taxi.startMovement(
                new Movement(A, B, 50.0, 0.0)
        ));

        assertFalse(taxi.advanceMovement(2.0));

        TaxiPositionSnapshot duringMovement =
                taxi.getPositionSnapshot();

        TaxiPositionSnapshot expectedDuringMovement =
                new TaxiPositionSnapshot(
                        A,
                        Optional.of(
                                new Movement(A, B, 50.0, 20.0)
                        )
                );

        assertEquals(
                expectedDuringMovement,
                duringMovement
        );

        // Act
        assertTrue(taxi.advanceMovement(3.0));

        TaxiPositionSnapshot afterArrival =
                taxi.getPositionSnapshot();

        // Assert
        assertEquals(
                new TaxiPositionSnapshot(
                        B,
                        Optional.empty()
                ),
                afterArrival
        );

        assertEquals(
                expectedDuringMovement,
                duringMovement
        );
    }
}