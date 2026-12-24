package application.movement;

import model.network.AStar;
import model.network.Node;
import model.network.RoadNetwork;
import model.network.RoadNetworkService;
import model.taxi.Movement;
import model.taxi.Taxi;
import model.taxi.TaxiSnapshot;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TaxiMovementServiceTest {

    private static final long A = 101L;
    private static final long B = 102L;
    private static final long C = 103L;
    private static final long D = 104L;

    private static final double TAXI_SPEED = 10.0;

    private RoadNetwork roadNetwork;
    private RoadNetworkService roadNetworkService;
    private Taxi taxi;
    private TaxiMovementService movementService;

    @BeforeEach
    void setUp() {

        roadNetwork = new RoadNetwork(Map.of(
                A, new Node(A, 44.5110, 11.3470),
                B, new Node(B, 44.5115, 11.3470),
                C, new Node(C, 44.5120, 11.3470),
                D, new Node(D, 44.5125, 11.3470)
        ));

        roadNetwork.addEdge(A, B, 3.0);
        roadNetwork.addEdge(B, C, 2.0);
        roadNetwork.addEdge(C, D, 7.0);

        roadNetworkService = new RoadNetworkService(
                roadNetwork,
                new AStar(roadNetwork)
        );

        taxi = new Taxi(A, TAXI_SPEED);

        movementService = new TaxiMovementService(
                roadNetworkService,
                taxi
        );
    }

    @Test
    void shouldStartGeographicallyValidRoute() {
        // Act
        boolean result = movementService.startRoute(
                List.of(A, B, C, D)
        );

        // Assert
        assertTrue(result);
        assertTrue(taxi.isMoving());
        assertEquals(A, taxi.getCurrentNode());

        assertEquals(
                new Movement(A, B, 3.0, 0.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldExecuteEntireRouteThroughClockTicks() {
        // Arrange
        assertTrue(movementService.startRoute(
                List.of(A, B, C, D)
        ));

        // Act
        movementService.tick(1.0);

        // Assert
        assertEquals(C, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());

        assertEquals(
                new Movement(C, D, 7.0, 5.0),
                taxi.getActiveMovement().orElseThrow()
        );

        movementService.tick(0.2);

        assertEquals(D, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "Non-adjacent destination, 101, 103",
            "Against one-way road, 102, 101",
            "Unknown starting node, 999, 102",
            "Unknown destination, 101, 999",
            "Current node without connecting edge, 101, 101"
    })
    void shouldRejectRouteWithoutValidConnectingEdge(
            String scenario,
            long initialNode,
            long destination
    ) {
        // Arrange
        Taxi stationaryTaxi = new Taxi(
                initialNode,
                TAXI_SPEED
        );

        TaxiMovementService service =
                new TaxiMovementService(
                        roadNetworkService,
                        stationaryTaxi
                );

        TaxiSnapshot originalSnapshot =
                stationaryTaxi.getSnapshot();

        // Act
        boolean result = service.startRoute(
                List.of(initialNode, destination)
        );

        // Assert
        assertFalse(result);

        assertEquals(
                originalSnapshot,
                stationaryTaxi.getSnapshot()
        );
    }

    @Test
    void shouldRejectRouteWithInvalidIntermediateEdge() {

        assertRejectedWithoutChangingTaxi(
                List.of(A, B, D)
        );
    }

    @Test
    void shouldRejectRouteAgainstOneWayRoad() {

        assertRejectedWithoutChangingTaxi(
                List.of(A, B, A)
        );
    }

    @Test
    void shouldRejectRouteContainingUnknownNode() {

        assertRejectedWithoutChangingTaxi(
                List.of(A, B, 999L)
        );
    }

    @Test
    void shouldRejectRouteStartingFromDifferentNode() {

        assertRejectedWithoutChangingTaxi(
                List.of(B, C, D)
        );
    }

    @Test
    void shouldRejectNullRoute() {

        assertRejectedWithoutChangingTaxi(null);
    }

    @Test
    void shouldRejectEmptyRoute() {

        assertRejectedWithoutChangingTaxi(
                List.of()
        );
    }

    @Test
    void shouldRejectRouteContainingOnlyOneNode() {

        assertRejectedWithoutChangingTaxi(
                List.of(A)
        );
    }

    @Test
    void shouldRejectRouteContainingNullNode() {

        assertRejectedWithoutChangingTaxi(
                Arrays.asList(A, null, C)
        );
    }

    @Test
    void shouldRejectNewRouteWhileTaxiIsMoving() {
        // Arrange
        roadNetwork.addEdge(C, A, 4.0);

        assertTrue(movementService.startRoute(
                List.of(A, B, C, D)
        ));

        movementService.tick(1.0);

        // Act & Assert
        assertRejectedWithoutChangingTaxi(
                List.of(C, A)
        );

        // Verify that the original route remains executable
        movementService.tick(0.2);

        assertEquals(D, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(longs = {B, C})
    void shouldPreserveActiveMovementWhenNewRouteIsRejected(
            long destination
    ) {
        // Arrange
        roadNetwork.addEdge(A, C, 8.0);

        assertTrue(movementService.startRoute(
                List.of(A, B)
        ));

        movementService.tick(0.1);

        assertEquals(
                new Movement(A, B, 3.0, 1.0),
                taxi.getActiveMovement().orElseThrow()
        );

        // Act & Assert
        assertRejectedWithoutChangingTaxi(
                List.of(A, destination)
        );

        // Verify that the original route remains executable
        movementService.tick(0.2);

        assertEquals(B, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
    }

    @Test
    void shouldInitializeMovementUsingLowestConnectingEdgeDistance() {
        // Arrange
        roadNetwork.addEdge(A, B, 5.0);
        roadNetwork.addEdge(A, B, 2.0);

        // Act
        boolean result = movementService.startRoute(
                List.of(A, B)
        );

        // Assert
        assertTrue(result);

        assertEquals(
                new Movement(A, B, 2.0, 0.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldAdvanceMovementWhenTickOccurs() {
        // Arrange
        assertTrue(movementService.startRoute(
                List.of(A, B)
        ));

        // Act
        movementService.tick(0.2);

        // Assert
        assertTrue(taxi.isMoving());
        assertEquals(A, taxi.getCurrentNode());

        assertEquals(
                new Movement(A, B, 3.0, 2.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldCompleteSingleSegmentRouteWhenDestinationIsReached() {
        // Arrange
        assertTrue(movementService.startRoute(
                List.of(A, B)
        ));

        // Act
        movementService.tick(0.3);

        // Assert
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
        assertEquals(B, taxi.getCurrentNode());
    }

    @Test
    void shouldRejectNullTaxiWhenCreated() {

        assertThrows(
                NullPointerException.class,
                () -> new TaxiMovementService(
                        roadNetworkService,
                        null
                )
        );
    }

    @Test
    void shouldRejectNullRoadNetworkServiceWhenCreated() {

        assertThrows(
                NullPointerException.class,
                () -> new TaxiMovementService(
                        null,
                        taxi
                )
        );
    }

    private void assertRejectedWithoutChangingTaxi(
            List<Long> nodeIds
    ) {

        TaxiSnapshot before = taxi.getSnapshot();

        assertFalse(
                movementService.startRoute(nodeIds)
        );

        assertEquals(
                before,
                taxi.getSnapshot()
        );
    }
}