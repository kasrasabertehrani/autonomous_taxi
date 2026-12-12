package model;

import jason.environment.grid.Location;
import model.request.RequestId;
import model.request.TransportationRequest;
import model.taxi.Taxi;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

public class TaxiTest {

    @Test
    void shouldBeAvailableWhenCreated() {
        // Arrange & Act
        Taxi taxi = new Taxi(0L);

        // Assert
        assertTrue(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
        assertTrue(taxi.getCurrentRequest().isEmpty());
        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }

    @Test
    void shouldAcceptTransportationRequestWhenAvailable() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        // Act
        boolean result = taxi.acceptRequest(request);

        // Assert
        assertTrue(result);
        assertEquals(Optional.of(request), taxi.getCurrentRequest());
        assertFalse(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
    }

    @Test
    void shouldRejectRequestWhenAlreadyCommitted() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest firstRequest = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        TransportationRequest secondRequest = new TransportationRequest(
                new RequestId("request-2"),
                new Location(3, 4),
                new Location(9, 1)
        );

        assertTrue(taxi.acceptRequest(firstRequest));

        // Act
        boolean result = taxi.acceptRequest(secondRequest);

        // Assert
        assertFalse(result);
        assertEquals(Optional.of(firstRequest), taxi.getCurrentRequest());
        assertFalse(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
    }

    @Test
    void shouldRejectNullRequestWithoutChangingState() {
        // Arrange
        Taxi taxi = new Taxi(0L);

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
    void shouldPickUpPassengerAtPickupLocation() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));

        Location currentLocation = new Location(5, 2);

        // Act
        boolean result = taxi.pickup(currentLocation);

        // Assert
        assertTrue(result);
        assertTrue(taxi.hasPassenger());
        assertFalse(taxi.isAvailable());
        assertEquals(Optional.of(request), taxi.getCurrentRequest());
    }

    @Test
    void shouldRejectPickupAtIncorrectLocation() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));

        // Act
        boolean result = taxi.pickup(new Location(4, 1));

        // Assert
        assertFalse(result);
        assertFalse(taxi.hasPassenger());
        assertFalse(taxi.isAvailable());
        assertEquals(Optional.of(request), taxi.getCurrentRequest());
    }

    @Test
    void shouldRejectPickupWithoutAcceptedRequest() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        // Act
        boolean result = taxi.pickup(new Location(5, 2));

        // Assert
        assertFalse(result);
        assertTrue(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
        assertTrue(taxi.getCurrentRequest().isEmpty());
    }

    @Test
    void shouldRejectPickupWhenAlreadyTransporting() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));
        assertTrue(taxi.pickup(new Location(5, 2)));

        // Act
        boolean result = taxi.pickup(new Location(5, 2));

        // Assert
        assertFalse(result);
        assertTrue(taxi.hasPassenger());
        assertFalse(taxi.isAvailable());
        assertEquals(Optional.of(request), taxi.getCurrentRequest());
    }

    @Test
    void shouldDropOffPassengerAtDestination() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));
        assertTrue(taxi.pickup(new Location(5, 2)));

        // Act
        boolean result = taxi.dropOff(new Location(8, 6));

        // Assert
        assertTrue(result);
        assertTrue(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
        assertTrue(taxi.getCurrentRequest().isEmpty());

        assertEquals(
                Optional.of(request.requestId()),
                taxi.getLastCompletedRequestId()
        );
    }

    @Test
    void shouldRejectDropOffBeforeReachingDestination() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));
        assertTrue(taxi.pickup(new Location(5, 2)));

        // Act
        boolean result = taxi.dropOff(new Location(7, 6));

        // Assert
        assertFalse(result);
        assertTrue(taxi.hasPassenger());
        assertFalse(taxi.isAvailable());
        assertEquals(Optional.of(request), taxi.getCurrentRequest());
        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }

    @Test
    void shouldRejectDropOffWhenAvailable() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        // Act
        boolean result = taxi.dropOff(new Location(8, 6));

        // Assert
        assertFalse(result);
        assertTrue(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
        assertTrue(taxi.getCurrentRequest().isEmpty());
        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }

    @Test
    void shouldRejectDropOffBeforePickingUpPassenger() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));

        // Act
        boolean result = taxi.dropOff(new Location(8, 6));

        // Assert
        assertFalse(result);
        assertFalse(taxi.hasPassenger());
        assertFalse(taxi.isAvailable());
        assertEquals(Optional.of(request), taxi.getCurrentRequest());
        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }

    @Test
    void shouldRecordCompletedRequestAfterSuccessfulDropOff() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));
        assertTrue(taxi.pickup(request.pickup()));

        // Act
        assertTrue(taxi.dropOff(request.destination()));

        // Assert
        assertEquals(
                Optional.of(request.requestId()),
                taxi.getLastCompletedRequestId()
        );
    }
    @Test
    void shouldNotRecordCompletionAfterUnsuccessfulDropOff() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));
        assertTrue(taxi.pickup(request.pickup()));

        // Act
        assertFalse(taxi.dropOff(new Location(7, 6)));

        // Assert
        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }
    @Test
    void shouldRecordMostRecentlyCompletedRequest() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest firstRequest = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        TransportationRequest secondRequest = new TransportationRequest(
                new RequestId("request-2"),
                new Location(8, 6),
                new Location(3, 4)
        );

        assertTrue(taxi.acceptRequest(firstRequest));
        assertTrue(taxi.pickup(firstRequest.pickup()));
        assertTrue(taxi.dropOff(firstRequest.destination()));

        // Act
        assertTrue(taxi.acceptRequest(secondRequest));
        assertTrue(taxi.pickup(secondRequest.pickup()));
        assertTrue(taxi.dropOff(secondRequest.destination()));

        // Assert
        assertEquals(
                Optional.of(secondRequest.requestId()),
                taxi.getLastCompletedRequestId()
        );
    }
    @Test
    void shouldCancelRequestBeforePickup() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));

        // Act
        boolean result = taxi.cancelBeforePickup(request.requestId());

        // Assert
        assertTrue(result);
        assertTrue(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
        assertTrue(taxi.getCurrentRequest().isEmpty());
        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }
    @Test
    void shouldRejectCancellationForUnrelatedRequest() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));

        // Act
        boolean result = taxi.cancelBeforePickup(
                new RequestId("request-2")
        );

        // Assert
        assertFalse(result);
        assertFalse(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
        assertEquals(Optional.of(request), taxi.getCurrentRequest());
    }
    @Test
    void shouldRejectCancellationWhenAvailable() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        // Act
        boolean result = taxi.cancelBeforePickup(
                new RequestId("request-1")
        );

        // Assert
        assertFalse(result);
        assertTrue(taxi.isAvailable());
        assertTrue(taxi.getCurrentRequest().isEmpty());
    }
    @Test
    void shouldRejectCancellationBeforePickupWhenPassengerIsOnBoard() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));
        assertTrue(taxi.pickup(request.pickup()));

        // Act
        boolean result = taxi.cancelBeforePickup(request.requestId());

        // Assert
        assertFalse(result);
        assertTrue(taxi.hasPassenger());
        assertFalse(taxi.isAvailable());
        assertEquals(Optional.of(request), taxi.getCurrentRequest());
    }
    @Test
    void shouldDropOffPassengerEarly() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));
        assertTrue(taxi.pickup(request.pickup()));

        // Act
        boolean result = taxi.earlyDropOff(request.requestId());

        // Assert
        assertTrue(result);
        assertTrue(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
        assertTrue(taxi.getCurrentRequest().isEmpty());
        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }
    @Test
    void shouldRejectEarlyDropOffWithoutPassenger() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));

        // Act
        boolean result = taxi.earlyDropOff(request.requestId());

        // Assert
        assertFalse(result);
        assertFalse(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
        assertEquals(Optional.of(request), taxi.getCurrentRequest());
    }
    @Test
    void shouldRejectEarlyDropOffForUnrelatedRequest() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));
        assertTrue(taxi.pickup(request.pickup()));

        // Act
        boolean result = taxi.earlyDropOff(
                new RequestId("request-2")
        );

        // Assert
        assertFalse(result);
        assertTrue(taxi.hasPassenger());
        assertFalse(taxi.isAvailable());
        assertEquals(Optional.of(request), taxi.getCurrentRequest());
    }
    @Test
    void shouldPreserveLastCompletedRequestAfterEarlyDropOff() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest firstRequest = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        TransportationRequest secondRequest = new TransportationRequest(
                new RequestId("request-2"),
                new Location(8, 6),
                new Location(3, 4)
        );

        assertTrue(taxi.acceptRequest(firstRequest));
        assertTrue(taxi.pickup(firstRequest.pickup()));
        assertTrue(taxi.dropOff(firstRequest.destination()));

        assertTrue(taxi.acceptRequest(secondRequest));
        assertTrue(taxi.pickup(secondRequest.pickup()));

        // Act
        boolean result = taxi.earlyDropOff(secondRequest.requestId());

        // Assert
        assertTrue(result);
        assertTrue(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());

        assertEquals(
                Optional.of(firstRequest.requestId()),
                taxi.getLastCompletedRequestId()
        );
    }
}
