package model;

import model.city.Node;
import model.city.RoadNetwork;
import model.taxi.Movement;
import model.taxi.Taxi;
import model.taxi.TaxiPositionSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import view.MapProjection;
import view.TaxiPositionProjection;

import java.awt.geom.Point2D;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class TaxiPositionProjectionTest {

    private static final long A = 101L;
    private static final long B = 102L;

    private static final double DELTA = 0.000001;

    private RoadNetwork roadNetwork;
    private MapProjection mapProjection;
    private TaxiPositionProjection taxiProjection;

    @BeforeEach
    void setUp() {

        Node first = new Node(A, -1.0, 10.0);
        Node second = new Node(B, 1.0, 12.0);

        roadNetwork = new RoadNetwork(
                Map.of(A, first, B, second)
        );

        mapProjection = new MapProjection(
                roadNetwork.getNodes(),
                200,
                200,
                20
        );

        taxiProjection =
                new TaxiPositionProjection(roadNetwork);
    }

    @Test
    void shouldProjectStationaryTaxiAtCurrentNode() {

        // Arrange
        TaxiPositionSnapshot snapshot =
                new TaxiPositionSnapshot(
                        A,
                        Optional.empty()
                );

        // Act
        Point2D position =
                taxiProjection.project(snapshot, mapProjection);

        // Assert
        assertPoint(20, 180, position);
    }

    @Test
    void shouldProjectTaxiAtStartOfMovement() {

        // Arrange
        Movement movement =
                new Movement(A, B, 50.0, 0.0);

        TaxiPositionSnapshot snapshot =
                new TaxiPositionSnapshot(
                        A,
                        Optional.of(movement)
                );

        // Act
        Point2D position =
                taxiProjection.project(snapshot, mapProjection);

        // Assert
        assertPoint(20, 180, position);
    }

    @Test
    void shouldInterpolateTaxiPositionDuringMovement() {

        // Arrange
        Movement movement =
                new Movement(A, B, 50.0, 20.0);

        TaxiPositionSnapshot snapshot =
                new TaxiPositionSnapshot(
                        A,
                        Optional.of(movement)
                );

        // Act
        Point2D position =
                taxiProjection.project(snapshot, mapProjection);

        // Assert
        assertPoint(84, 116, position);
    }

    @Test
    void shouldProjectTaxiMovingInOppositeDirection() {

        // Arrange
        Movement movement =
                new Movement(B, A, 40.0, 10.0);

        TaxiPositionSnapshot snapshot =
                new TaxiPositionSnapshot(
                        B,
                        Optional.of(movement)
                );

        // Act
        Point2D position =
                taxiProjection.project(snapshot, mapProjection);

        // Assert
        assertPoint(140, 60, position);
    }

    @Test
    void shouldProjectTaxiAtDestinationAfterArrival() {

        // Arrange
        Taxi taxi = new Taxi(A, 10.0);

        taxi.startMovement(
                new Movement(A, B, 50.0, 0.0)
        );

        taxi.advanceMovement(5.0);

        // Act
        Point2D position = taxiProjection.project(
                taxi.getPositionSnapshot(),
                mapProjection
        );

        // Assert
        assertPoint(180, 20, position);
    }

    @Test
    void shouldPreserveMovementProgressWhenViewportChanges() {

        // Arrange
        Movement movement =
                new Movement(A, B, 50.0, 20.0);

        TaxiPositionSnapshot snapshot =
                new TaxiPositionSnapshot(
                        A,
                        Optional.of(movement)
                );

        MapProjection resizedProjection =
                new MapProjection(
                        roadNetwork.getNodes(),
                        800,
                        400,
                        20
                );

        // Act
        Point2D position = taxiProjection.project(
                snapshot,
                resizedProjection
        );

        // Assert
        assertPoint(364, 236, position);
    }

    @Test
    void shouldRejectUnknownTaxiNode() {

        // Arrange
        TaxiPositionSnapshot snapshot =
                new TaxiPositionSnapshot(
                        999L,
                        Optional.empty()
                );

        // Act & Assert
        assertThrows(
                IllegalStateException.class,
                () -> taxiProjection.project(
                        snapshot,
                        mapProjection
                )
        );
    }

    private void assertPoint(
            double expectedX,
            double expectedY,
            Point2D actual
    ) {

        assertEquals(expectedX, actual.getX(), DELTA);
        assertEquals(expectedY, actual.getY(), DELTA);
    }
}
