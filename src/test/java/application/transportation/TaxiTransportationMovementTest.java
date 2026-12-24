package application.transportation;

import model.network.AStar;
import model.network.Node;
import model.network.RoadNetwork;
import model.network.RoadNetworkService;
import model.taxi.Movement;
import model.taxi.Taxi;
import model.taxi.TaxiSnapshot;
import model.trip.RequestId;
import model.trip.TripRequest;
import model.trip.fare.FarePolicy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class TaxiTransportationMovementTest {

    private static final long A = 101L;
    private static final long B = 102L;
    private static final long C = 103L;
    private static final long D = 104L;

    private static final double TAXI_SPEED = 10.0;

    private static final FarePolicy FARE_POLICY =
            new FarePolicy(200L, 150L);

    private RoadNetwork roadNetwork;
    private RoadNetworkService roadNetworkService;
    private Taxi taxi;
    private TaxiTransportationService transportationService;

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

        transportationService = new TaxiTransportationService(
                roadNetworkService,
                taxi,
                FARE_POLICY
        );
    }

    @Test
    void shouldStartGeographicallyValidRoute() {

        // Act
        boolean result = transportationService.startRoute(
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
        assertTrue(transportationService.startRoute(
                List.of(A, B, C, D)
        ));

        // Act
        transportationService.tick(1.0);

        // Assert
        assertEquals(C, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());

        assertEquals(
                new Movement(C, D, 7.0, 5.0),
                taxi.getActiveMovement().orElseThrow()
        );

        transportationService.tick(0.2);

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

        TaxiTransportationService service =
                new TaxiTransportationService(
                        roadNetworkService,
                        stationaryTaxi,
                        FARE_POLICY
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

        assertTrue(transportationService.startRoute(
                List.of(A, B, C, D)
        ));

        transportationService.tick(1.0);

        // Act & Assert
        assertRejectedWithoutChangingTaxi(
                List.of(C, A)
        );

        // Original route remains executable
        transportationService.tick(0.2);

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

        assertTrue(transportationService.startRoute(
                List.of(A, B)
        ));

        transportationService.tick(0.1);

        assertEquals(
                new Movement(A, B, 3.0, 1.0),
                taxi.getActiveMovement().orElseThrow()
        );

        // Act & Assert
        assertRejectedWithoutChangingTaxi(
                List.of(A, destination)
        );

        transportationService.tick(0.2);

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
        boolean result = transportationService.startRoute(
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
        assertTrue(transportationService.startRoute(
                List.of(A, B)
        ));

        // Act
        transportationService.tick(0.2);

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
        assertTrue(transportationService.startRoute(
                List.of(A, B)
        ));

        // Act
        transportationService.tick(0.3);

        // Assert
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
        assertEquals(B, taxi.getCurrentNode());
    }

    @Test
    void shouldRejectNullTaxiWhenCreated() {

        assertThrows(
                NullPointerException.class,
                () -> new TaxiTransportationService(
                        roadNetworkService,
                        null,
                        FARE_POLICY
                )
        );
    }

    @Test
    void shouldRejectNullRoadNetworkServiceWhenCreated() {

        assertThrows(
                NullPointerException.class,
                () -> new TaxiTransportationService(
                        null,
                        taxi,
                        FARE_POLICY
                )
        );
    }

    @Test
    void shouldRejectNullFarePolicyWhenCreated() {

        assertThrows(
                NullPointerException.class,
                () -> new TaxiTransportationService(
                        roadNetworkService,
                        taxi,
                        null
                )
        );
    }

    @Test
    void shouldAllowPickupOnlyAfterArrivalAtPickupLocation() {

        // Arrange
        TripRequest request = TripRequest.direct(
                new RequestId("request-1"),
                B,
                C
        );

        assertTrue(taxi.acceptRequest(request));

        // Pickup is not allowed at an incorrect location
        assertFalse(transportationService.pickup());
        assertFalse(taxi.hasPassenger());

        // Travel towards pickup
        assertTrue(transportationService.startRoute(
                List.of(A, B)
        ));

        assertFalse(transportationService.pickup());

        transportationService.tick(0.3);

        assertEquals(B, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());

        // Act
        boolean pickedUp = transportationService.pickup();

        // Assert
        assertTrue(pickedUp);
        assertTrue(taxi.hasPassenger());

        // Repeated pickup is not allowed
        assertFalse(transportationService.pickup());
    }

    @Test
    void shouldRejectPickupWithoutAcceptedRequest() {

        // Act
        boolean result = transportationService.pickup();

        // Assert
        assertFalse(result);
        assertFalse(taxi.hasPassenger());
        assertTrue(taxi.isAvailable());
    }

    @Test
    void shouldExecuteCompleteTransportationAndSettleFare() {

        // Arrange
        TripRequest request = TripRequest.direct(
                new RequestId("request-1"),
                B,
                D
        );

        assertTrue(taxi.acceptRequest(request));

        // Unpaid approach journey: A -> B
        assertTrue(transportationService.startRoute(
                List.of(A, B)
        ));

        transportationService.tick(0.3);

        assertTrue(transportationService.pickup());

        // Passenger journey: B -> C -> D
        assertTrue(transportationService.startRoute(
                List.of(B, C, D)
        ));

        transportationService.tick(1.0);

        assertEquals(D, taxi.getCurrentNode());

        assertEquals(
                9.0,
                taxi.getPassengerDistanceTravelled(),
                0.000001
        );

        assertEquals(0L, taxi.getEarnedIncomeCents());

        // Act
        assertTrue(transportationService.dropOff());

        // Assert
        assertTrue(taxi.isAvailable());
        assertFalse(taxi.isMoving());
        assertFalse(taxi.hasPassenger());

        assertTrue(taxi.getCurrentRequest().isEmpty());

        assertEquals(
                Optional.of(request.requestId()),
                taxi.getLastCompletedRequestId()
        );

        assertEquals(201L, taxi.getEarnedIncomeCents());
    }

    private void assertRejectedWithoutChangingTaxi(
            List<Long> nodeIds
    ) {

        TaxiSnapshot before = taxi.getSnapshot();

        assertFalse(
                transportationService.startRoute(nodeIds)
        );

        assertEquals(
                before,
                taxi.getSnapshot()
        );
    }
}