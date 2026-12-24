package model.taxi;

import model.network.Route;
import model.network.RouteSegment;
import model.trip.RequestId;

import model.trip.TripRequest;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class GeographicalTaxiTransportationTest {

    private static final long A = 9168219141L;
    private static final long B = 2400707716L;
    private static final long C = 1455212850L;

    private static final double TAXI_SPEED = 10.0;
    private static final double MOVEMENT_DISTANCE = 100.0;

    private static final TripRequest REQUEST =
            TripRequest.direct(
                    new RequestId("request-1"),
                    B,
                    C
            );

    @Test
    void shouldAcceptGeographicalRequestWhenAvailable() {
        // Arrange
        Taxi taxi = new Taxi(A);

        // Act
        boolean result = taxi.acceptRequest(REQUEST);

        // Assert
        assertTrue(result);
        assertFalse(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());

        assertEquals(
                Optional.of(REQUEST),
                taxi.getCurrentRequest()
        );

        assertEquals(A, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
    }

    @Test
    void shouldPickUpPassengerAfterArrivingAtPickupNode() {
        // Arrange
        Taxi taxi = new Taxi(A, TAXI_SPEED);

        assertTrue(taxi.acceptRequest(REQUEST));

        moveTaxi(taxi, A, B);

        // Act
        boolean result = taxi.pickup();

        // Assert
        assertTrue(result);
        assertTrue(taxi.hasPassenger());
        assertFalse(taxi.isAvailable());

        assertEquals(
                Optional.of(REQUEST),
                taxi.getCurrentRequest()
        );

        assertEquals(B, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }

    @Test
    void shouldRejectPickupAtIncorrectNode() {
        // Arrange
        Taxi taxi = new Taxi(A);

        assertTrue(taxi.acceptRequest(REQUEST));

        // Act
        boolean result = taxi.pickup();

        // Assert
        assertFalse(result);
        assertFalse(taxi.hasPassenger());
        assertFalse(taxi.isAvailable());

        assertEquals(
                Optional.of(REQUEST),
                taxi.getCurrentRequest()
        );
    }

    @Test
    void shouldRejectPickupWhileMovingFromPickupNode() {
        // Arrange
        Taxi taxi = new Taxi(B, TAXI_SPEED);

        assertTrue(taxi.acceptRequest(REQUEST));
        assertTrue(taxi.startRoute(createRoute(B, C)));

        assertFalse(taxi.advanceMovement(5.0));

        assertEquals(B, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());

        // Act
        boolean result = taxi.pickup();

        // Assert
        assertFalse(result);
        assertFalse(taxi.hasPassenger());
        assertTrue(taxi.isMoving());

        assertEquals(
                Optional.of(REQUEST),
                taxi.getCurrentRequest()
        );
    }

    @Test
    void shouldRejectPickupWithoutAcceptedRequest() {
        // Arrange
        Taxi taxi = new Taxi(B);

        // Act
        boolean result = taxi.pickup();

        // Assert
        assertFalse(result);
        assertFalse(taxi.hasPassenger());
        assertTrue(taxi.isAvailable());
        assertTrue(taxi.getCurrentRequest().isEmpty());
    }

    @Test
    void shouldRejectPickupWhenPassengerIsAlreadyOnBoard() {
        // Arrange
        Taxi taxi = new Taxi(B);

        assertTrue(taxi.acceptRequest(REQUEST));
        assertTrue(taxi.pickup());

        // Act
        boolean result = taxi.pickup();

        // Assert
        assertFalse(result);
        assertTrue(taxi.hasPassenger());
        assertFalse(taxi.isAvailable());

        assertEquals(
                Optional.of(REQUEST),
                taxi.getCurrentRequest()
        );
    }

    @Test
    void shouldCompleteRequestAfterDroppingOffPassenger() {
        // Arrange
        Taxi taxi = new Taxi(A, TAXI_SPEED);

        assertTrue(taxi.acceptRequest(REQUEST));

        moveTaxi(taxi, A, B);

        assertTrue(taxi.pickup());

        moveTaxi(taxi, B, C);

        // Act
        boolean result = taxi.dropOff(0L);

        // Assert
        assertTrue(result);
        assertFalse(taxi.hasPassenger());
        assertTrue(taxi.isAvailable());
        assertTrue(taxi.getCurrentRequest().isEmpty());

        assertEquals(
                Optional.of(REQUEST.requestId()),
                taxi.getLastCompletedRequestId()
        );

        assertEquals(C, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
    }

    @Test
    void shouldRejectDropoffAtIncorrectNode() {
        // Arrange
        Taxi taxi = new Taxi(B);

        assertTrue(taxi.acceptRequest(REQUEST));
        assertTrue(taxi.pickup());

        // Act
        boolean result = taxi.dropOff(0L);

        // Assert
        assertFalse(result);
        assertTrue(taxi.hasPassenger());
        assertFalse(taxi.isAvailable());

        assertEquals(
                Optional.of(REQUEST),
                taxi.getCurrentRequest()
        );

        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }

    @Test
    void shouldRejectDropoffWhileMovingFromDestination() {
        // Arrange
        Taxi taxi = new Taxi(B, TAXI_SPEED);

        assertTrue(taxi.acceptRequest(REQUEST));
        assertTrue(taxi.pickup());

        moveTaxi(taxi, B, C);

        assertTrue(taxi.startRoute(createRoute(C, A)));

        assertFalse(taxi.advanceMovement(5.0));

        assertEquals(C, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());

        // Act
        boolean result = taxi.dropOff(0L);

        // Assert
        assertFalse(result);
        assertTrue(taxi.hasPassenger());
        assertTrue(taxi.isMoving());

        assertEquals(
                Optional.of(REQUEST),
                taxi.getCurrentRequest()
        );

        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }

    @Test
    void shouldRejectDropoffWithoutPickingUpPassenger() {
        // Arrange
        Taxi taxi = new Taxi(C);

        assertTrue(taxi.acceptRequest(REQUEST));

        // Act
        boolean result = taxi.dropOff(0L);

        // Assert
        assertFalse(result);
        assertFalse(taxi.hasPassenger());
        assertFalse(taxi.isAvailable());

        assertEquals(
                Optional.of(REQUEST),
                taxi.getCurrentRequest()
        );

        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }

    @Test
    void shouldRejectDropoffWithoutAcceptedRequest() {
        // Arrange
        Taxi taxi = new Taxi(C);

        // Act
        boolean result = taxi.dropOff(0L);

        // Assert
        assertFalse(result);
        assertFalse(taxi.hasPassenger());
        assertTrue(taxi.isAvailable());
        assertTrue(taxi.getCurrentRequest().isEmpty());
        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }

    @Test
    void shouldCaptureCompleteInitialTaxiSnapshot() {
        // Arrange
        Taxi taxi = new Taxi(A);

        // Act
        TaxiSnapshot snapshot = taxi.getSnapshot();

        // Assert
        assertEquals(
                new TaxiSnapshot(
                        new TaxiPositionSnapshot(
                                A, Optional.empty()
                        ),
                        new TaxiTransportationSnapshot(
                                TaxiStatus.AVAILABLE,
                                Optional.empty()
                        ),
                        0L
                ),

                snapshot
        );
    }

    @Test
    void shouldPreserveCapturedSnapshotAfterTaxiStateChanges() {
        // Arrange
        Taxi taxi = new Taxi(A, TAXI_SPEED);

        assertTrue(taxi.acceptRequest(REQUEST));

        TaxiSnapshot beforePickup = taxi.getSnapshot();

        // Act
        moveTaxi(taxi, A, B);

        assertTrue(taxi.pickup());

        TaxiSnapshot afterPickup = taxi.getSnapshot();

        // Assert
        assertEquals(
                new TaxiSnapshot(
                        new TaxiPositionSnapshot(
                                A, Optional.empty()
                        ),
                        new TaxiTransportationSnapshot(
                                TaxiStatus.GOING_TO_PICKUP,
                                Optional.of(REQUEST)
                        ),
                        0L
                ),
                beforePickup
        );

        assertEquals(
                new TaxiSnapshot(
                        new TaxiPositionSnapshot(
                                B, Optional.empty()
                        ),
                        new TaxiTransportationSnapshot(
                                TaxiStatus.TRANSPORTING,
                                Optional.of(REQUEST)
                        ),
                        0L
                ),
                afterPickup
        );
    }

    @Test
    void shouldHaveCorrectInitialState() {
        // Arrange
        Taxi taxi = new Taxi(A);

        // Assert
        assertEquals(A, taxi.getCurrentNode());

        assertTrue(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
        assertTrue(taxi.getCurrentRequest().isEmpty());
        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }

    @Test
    void shouldRejectRequestWhenAlreadyCommitted() {
        // Arrange
        Taxi taxi = new Taxi(A);

        TripRequest secondRequest =
                TripRequest.direct(
                        new RequestId("request-2"),
                        A,
                        B
                );

        assertTrue(taxi.acceptRequest(REQUEST));

        // Act
        boolean result = taxi.acceptRequest(secondRequest);

        // Assert
        assertFalse(result);

        assertEquals(
                Optional.of(REQUEST),
                taxi.getCurrentRequest()
        );

        assertFalse(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
    }

    @Test
    void shouldRejectNullRequestWithoutChangingState() {
        // Arrange
        Taxi taxi = new Taxi(A);

        // Act & Assert
        assertThrows(
                NullPointerException.class,
                () -> taxi.acceptRequest(null)
        );

        assertTrue(taxi.getCurrentRequest().isEmpty());
        assertTrue(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
    }

    @Test
    void shouldRecordMostRecentlyCompletedRequest() {

        // Arrange
        Taxi taxi = new Taxi(A, TAXI_SPEED);

        TripRequest firstRequest =
                TripRequest.direct(
                        new RequestId("request-1"),
                        A,
                        B
                );

        TripRequest secondRequest =
                TripRequest.direct(
                        new RequestId("request-2"),
                        B,
                        C
                );

        assertTrue(taxi.acceptRequest(firstRequest));
        assertTrue(taxi.pickup());

        moveTaxi(taxi, A, B);

        assertTrue(taxi.dropOff(0L));

        assertEquals(
                Optional.of(firstRequest.requestId()),
                taxi.getLastCompletedRequestId()
        );

        // Act
        assertTrue(taxi.acceptRequest(secondRequest));
        assertTrue(taxi.pickup());

        moveTaxi(taxi, B, C);

        assertTrue(taxi.dropOff(0L));

        // Assert
        assertEquals(
                Optional.of(secondRequest.requestId()),
                taxi.getLastCompletedRequestId()
        );

        assertTrue(taxi.isAvailable());
        assertTrue(taxi.getCurrentRequest().isEmpty());
        assertFalse(taxi.hasPassenger());
    }

    @Test
    void shouldRejectRequestWhileMoving() {
        // Arrange
        Taxi taxi = new Taxi(A);

        Route route = createRoute(A, B);

        assertTrue(taxi.startRoute(route));

        // Act
        boolean result = taxi.acceptRequest(REQUEST);

        // Assert
        assertFalse(result);
        assertTrue(taxi.isMoving());
        assertTrue(taxi.getCurrentRequest().isEmpty());

        assertEquals(
                Optional.of(
                        new Movement(
                                A, B, MOVEMENT_DISTANCE, 0.0
                        )
                ),
                taxi.getActiveMovement()
        );
    }

    private Route createRoute(long from, long to) {
        return new Route(List.of(
                new RouteSegment(
                        from, to, MOVEMENT_DISTANCE
                )
        ));
    }

    private void moveTaxi(Taxi taxi, long from, long to) {
        assertTrue(taxi.startRoute(createRoute(from, to)));

        assertTrue(
                taxi.advanceMovement(
                        MOVEMENT_DISTANCE / TAXI_SPEED
                )
        );

        assertEquals(to, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
    }
    @Test
    void shouldIncludeAcceptedTripRequestInSnapshot() {

        // Arrange
        Taxi taxi = new Taxi(A);

        assertTrue(taxi.acceptRequest(REQUEST));

        // Act
        TaxiSnapshot snapshot = taxi.getSnapshot();

        // Assert
        assertEquals(
                new TaxiTransportationSnapshot(
                        TaxiStatus.GOING_TO_PICKUP,
                        Optional.of(REQUEST)
                ),
                snapshot.transportation()
        );
    }
    @Test
    void shouldNotReplaceAcceptedTripRequest() {

        // Arrange
        Taxi taxi = new Taxi(A);

        TripRequest replacement = TripRequest.direct(
                new RequestId("request-2"),
                A,
                C
        );

        assertTrue(taxi.acceptRequest(REQUEST));

        // Act
        boolean result = taxi.acceptRequest(replacement);

        // Assert
        assertFalse(result);

        assertEquals(
                Optional.of(REQUEST),
                taxi.getCurrentRequest()
        );

        assertFalse(taxi.isAvailable());
    }
}