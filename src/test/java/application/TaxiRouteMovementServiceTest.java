package application;

import model.city.AStar;
import model.city.Node;
import model.city.RoadNetwork;
import model.service.RoadNetworkService;
import model.taxi.Movement;
import model.taxi.Taxi;
import model.taxi.TaxiSnapshot;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TaxiRouteMovementServiceTest {

    private static final long A = 101L;
    private static final long B = 102L;
    private static final long C = 103L;
    private static final long D = 104L;

    private static final double TAXI_SPEED = 10.0;

    private RoadNetwork roadNetwork;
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

        RoadNetworkService roadNetworkService =
                new RoadNetworkService(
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

        assertTrue(
                movementService.startRoute(
                        List.of(A, B, C, D)
                )
        );

        assertTrue(taxi.isMoving());
        assertEquals(A, taxi.getCurrentNode());

        assertEquals(
                new Movement(A, B, 3.0, 0.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldExecuteEntireRouteThroughClockTicks() {

        assertTrue(
                movementService.startRoute(
                        List.of(A, B, C, D)
                )
        );

        movementService.tick(1.0);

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

    @Test
    void shouldRejectRouteWithNonAdjacentNodes() {

        assertRejectedWithoutChangingTaxi(
                List.of(A, C)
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

        assertRejectedWithoutChangingTaxi(List.of());
    }

    @Test
    void shouldRejectRouteContainingOnlyOneNode() {

        assertRejectedWithoutChangingTaxi(List.of(A));
    }

    @Test
    void shouldRejectRouteContainingNullNode() {

        assertRejectedWithoutChangingTaxi(
                Arrays.asList(A, null, C)
        );
    }

    @Test
    void shouldRejectNewRouteWhileTaxiIsMoving() {

        assertTrue(
                movementService.startRoute(
                        List.of(A, B, C, D)
                )
        );

        movementService.tick(1.0);

        assertRejectedWithoutChangingTaxi(
                List.of(C, D)
        );

        // Verify that the original route remains executable.
        movementService.tick(0.2);

        assertEquals(D, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
    }

    @Test
    void shouldAcceptSingleSegmentRoute() {

        assertTrue(
                movementService.startRoute(
                        List.of(A, B)
                )
        );

        movementService.tick(0.3);

        assertEquals(B, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
    }

    private void assertRejectedWithoutChangingTaxi(
            List<Long> nodeIds
    ) {

        TaxiSnapshot before = taxi.getSnapshot();

        assertFalse(
                movementService.startRoute(nodeIds)
        );

        assertEquals(before, taxi.getSnapshot());
    }
}