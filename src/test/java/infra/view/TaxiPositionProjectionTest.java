package infra.view;

import model.network.Node;
import model.network.RoadNetwork;
import model.network.Route;
import model.network.RouteSegment;
import model.taxi.Movement;
import model.taxi.Taxi;
import model.taxi.TaxiPositionSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.awt.geom.Point2D;
import java.util.List;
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

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "Start of movement, 101, 102, 50, 0, 20, 180",
            "Partial forward movement, 101, 102, 50, 20, 84, 116",
            "Partial reverse movement, 102, 101, 40, 10, 140, 60",
            "Completed movement snapshot, 101, 102, 50, 50, 180, 20"
    })
    void shouldInterpolateTaxiPositionDuringMovement(
            String scenario,
            long from,
            long to,
            double totalDistance,
            double distanceTravelled,
            double expectedX,
            double expectedY
    ) {

        Movement movement = new Movement(
                from, to, totalDistance, distanceTravelled
        );

        TaxiPositionSnapshot snapshot = new TaxiPositionSnapshot(
                from, Optional.of(movement)
        );

        Point2D position = taxiProjection.project(snapshot, mapProjection);

        assertPoint(expectedX, expectedY, position);
    }

    @Test
    void shouldProjectTaxiAtDestinationAfterArrival() {

        // Arrange
        Taxi taxi = new Taxi(A, 10.0);

        assertTrue(taxi.startRoute(
                new Route(List.of(
                        new RouteSegment(A, B, 50.0)
                ))
        ));

        assertTrue(taxi.advanceMovement(5.0));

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
        assertPoint(84, 116, taxiProjection.project(snapshot, mapProjection));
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

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "Unknown origin, 999, 102",
            "Unknown destination, 101, 999"
    })
    void shouldRejectMovementWithUnknownEndpoint(
            String scenario, long from, long to
    ) {

        TaxiPositionSnapshot snapshot = new TaxiPositionSnapshot(
                from, Optional.of(new Movement(from, to, 50.0, 20.0))
        );

        assertThrows(
                IllegalStateException.class,
                () -> taxiProjection.project(snapshot, mapProjection)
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
