package model.request;



import model.taxi.*;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class GeographicalTaxiTransportationTest {

    private static final long A = 9168219141L;
    private static final long B = 2400707716L;
    private static final long C = 1455212850L;

    @Test
    void shouldAcceptGeographicalRequestWhenAvailable() {

        // Arrange
        Taxi taxi = new Taxi(A);

        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        B,
                        C
                );

        // Act
        boolean result = taxi.acceptRequest(request);

        // Assert
        assertTrue(result);
        assertFalse(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());

        assertEquals(
                Optional.of(request),
                taxi.getCurrentRequest()
        );

        assertEquals(A, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
    }

    @Test
    void shouldPickUpPassengerAfterArrivingAtPickupNode() {

        // Arrange
        Taxi taxi = new Taxi(A, 10.0);

        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        B,
                        C
                );

        assertTrue(taxi.acceptRequest(request));

        assertTrue(taxi.startMovement(
                new Movement(A, B, 100.0, 0.0)
        ));

        assertTrue(taxi.advanceMovement(10.0));

        // Act
        boolean result = taxi.pickup();

        // Assert
        assertTrue(result);
        assertTrue(taxi.hasPassenger());
        assertFalse(taxi.isAvailable());

        assertEquals(
                Optional.of(request),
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

        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        B,
                        C
                );

        assertTrue(taxi.acceptRequest(request));

        // Act
        boolean result = taxi.pickup();

        // Assert
        assertFalse(result);
        assertFalse(taxi.hasPassenger());
        assertFalse(taxi.isAvailable());

        assertEquals(
                Optional.of(request),
                taxi.getCurrentRequest()
        );
    }
    @Test
    void shouldRejectPickupWhileMovingFromPickupNode() {

        // Arrange
        Taxi taxi = new Taxi(B);

        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        B,
                        C
                );

        assertTrue(taxi.acceptRequest(request));

        assertTrue(taxi.startMovement(
                new Movement(B, C, 100.0, 0.0)
        ));

        taxi.advanceMovement(5.0);

        assertEquals(B, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());

        // Act
        boolean result = taxi.pickup();

        // Assert
        assertFalse(result);
        assertFalse(taxi.hasPassenger());
        assertTrue(taxi.isMoving());

        assertEquals(
                Optional.of(request),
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

        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        B,
                        C
                );

        assertTrue(taxi.acceptRequest(request));
        assertTrue(taxi.pickup());

        // Act
        boolean result = taxi.pickup();

        // Assert
        assertFalse(result);
        assertTrue(taxi.hasPassenger());
        assertFalse(taxi.isAvailable());

        assertEquals(
                Optional.of(request),
                taxi.getCurrentRequest()
        );
    }

    @Test
    void shouldCompleteRequestAfterDroppingOffPassenger() {

        // Arrange
        Taxi taxi = new Taxi(A, 10.0);

        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        B,
                        C
                );

        assertTrue(taxi.acceptRequest(request));

        // Travel to pickup node
        assertTrue(taxi.startMovement(
                new Movement(A, B, 100.0, 0.0)
        ));

        assertTrue(taxi.advanceMovement(10.0));

        assertTrue(taxi.pickup());

        // Travel to destination
        assertTrue(taxi.startMovement(
                new Movement(B, C, 100.0, 0.0)
        ));

        assertTrue(taxi.advanceMovement(10.0));

        // Act
        boolean result = taxi.dropOff();

        // Assert
        assertTrue(result);
        assertFalse(taxi.hasPassenger());
        assertTrue(taxi.isAvailable());
        assertTrue(taxi.getCurrentRequest().isEmpty());

        assertEquals(
                Optional.of(request.requestId()),
                taxi.getLastCompletedRequestId()
        );

        assertEquals(C, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
    }

    @Test
    void shouldRejectDropoffAtIncorrectNode() {

        // Arrange
        Taxi taxi = new Taxi(B);

        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        B,
                        C
                );

        assertTrue(taxi.acceptRequest(request));
        assertTrue(taxi.pickup());

        // Act
        boolean result = taxi.dropOff();

        // Assert
        assertFalse(result);
        assertTrue(taxi.hasPassenger());
        assertFalse(taxi.isAvailable());

        assertEquals(
                Optional.of(request),
                taxi.getCurrentRequest()
        );

        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }

    @Test
    void shouldRejectDropoffWhileMovingFromDestination() {

        // Arrange
        Taxi taxi = new Taxi(B, 10.0);

        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        B,
                        C
                );

        assertTrue(taxi.acceptRequest(request));
        assertTrue(taxi.pickup());

        assertTrue(taxi.startMovement(
                new Movement(B, C, 100.0, 0.0)
        ));

        assertTrue(taxi.advanceMovement(10.0));

        // Start another movement before dropping off
        assertTrue(taxi.startMovement(
                new Movement(C, A, 100.0, 0.0)
        ));

        taxi.advanceMovement(5.0);

        assertEquals(C, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());

        // Act
        boolean result = taxi.dropOff();

        // Assert
        assertFalse(result);
        assertTrue(taxi.hasPassenger());
        assertTrue(taxi.isMoving());

        assertEquals(
                Optional.of(request),
                taxi.getCurrentRequest()
        );

        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }

    @Test
    void shouldRejectDropoffWithoutPickingUpPassenger() {

        // Arrange
        Taxi taxi = new Taxi(C);

        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        B,
                        C
                );

        assertTrue(taxi.acceptRequest(request));

        // Act
        boolean result = taxi.dropOff();

        // Assert
        assertFalse(result);
        assertFalse(taxi.hasPassenger());
        assertFalse(taxi.isAvailable());

        assertEquals(
                Optional.of(request),
                taxi.getCurrentRequest()
        );

        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }

    @Test
    void shouldRejectDropoffWithoutAcceptedRequest() {

        // Arrange
        Taxi taxi = new Taxi(C);

        // Act
        boolean result = taxi.dropOff();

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
                new TaxiPositionSnapshot(A, Optional.empty()),
                snapshot.position()
        );

        assertEquals(
                TaxiStatus.AVAILABLE,
                snapshot.transportation().status()
        );

        assertTrue(
                snapshot.transportation()
                        .currentRequest()
                        .isEmpty()
        );
    }
    @Test
    void shouldPreserveCapturedSnapshotAfterTaxiStateChanges() {

        // Arrange
        Taxi taxi = new Taxi(A, 10.0);

        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        B,
                        C
                );

        assertTrue(taxi.acceptRequest(request));

        TaxiSnapshot beforePickup = taxi.getSnapshot();

        // Act
        assertTrue(taxi.startMovement(
                new Movement(A, B, 100.0, 0.0)
        ));

        assertTrue(taxi.advanceMovement(10.0));
        assertTrue(taxi.pickup());

        TaxiSnapshot afterPickup = taxi.getSnapshot();

        // Assert previous snapshot
        assertEquals(
                new TaxiPositionSnapshot(A, Optional.empty()),
                beforePickup.position()
        );

        assertEquals(
                TaxiStatus.GOING_TO_PICKUP,
                beforePickup.transportation().status()
        );

        assertEquals(
                Optional.of(request),
                beforePickup.transportation().currentRequest()
        );

        // Assert new snapshot
        assertEquals(
                new TaxiPositionSnapshot(B, Optional.empty()),
                afterPickup.position()
        );

        assertEquals(
                TaxiStatus.TRANSPORTING,
                afterPickup.transportation().status()
        );

        assertEquals(
                Optional.of(request),
                afterPickup.transportation().currentRequest()
        );
    }
    @Test
    void shouldHaveCorrectInitialState() {

        Taxi taxi = new Taxi(A);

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

        GeographicalTransportationRequest firstRequest =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        B,
                        C
                );

        GeographicalTransportationRequest secondRequest =
                new GeographicalTransportationRequest(
                        new RequestId("request-2"),
                        A,
                        B
                );

        assertTrue(taxi.acceptRequest(firstRequest));

        // Act
        boolean result = taxi.acceptRequest(secondRequest);

        // Assert
        assertFalse(result);
        assertEquals(
                Optional.of(firstRequest),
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
        Taxi taxi = new Taxi(A, 10.0);

        GeographicalTransportationRequest firstRequest =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        A,
                        B
                );

        GeographicalTransportationRequest secondRequest =
                new GeographicalTransportationRequest(
                        new RequestId("request-2"),
                        B,
                        C
                );

        assertTrue(taxi.acceptRequest(firstRequest));
        assertTrue(taxi.pickup());

        assertTrue(taxi.startMovement(
                new Movement(A, B, 100.0, 0.0)
        ));

        assertTrue(taxi.advanceMovement(10.0));
        assertTrue(taxi.dropOff());

        assertEquals(
                Optional.of(firstRequest.requestId()),
                taxi.getLastCompletedRequestId()
        );

        // Act
        assertTrue(taxi.acceptRequest(secondRequest));
        assertTrue(taxi.pickup());

        assertTrue(taxi.startMovement(
                new Movement(B, C, 100.0, 0.0)
        ));

        assertTrue(taxi.advanceMovement(10.0));
        assertTrue(taxi.dropOff());

        // Assert
        assertEquals(
                Optional.of(secondRequest.requestId()),
                taxi.getLastCompletedRequestId()
        );

        assertTrue(taxi.isAvailable());
        assertTrue(taxi.getCurrentRequest().isEmpty());
        assertFalse(taxi.hasPassenger());
    }
}