package model.trip;



import model.request.RequestId;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TripRequestTest {

    private static final RequestId ID =
            new RequestId("request-1");

    private static final long PICKUP = 101L;
    private static final long DESTINATION = 102L;
    private static final long A = 103L;
    private static final long B = 104L;
    private static final long C = 105L;
    private static final long D = 106L;

    @Test
    void shouldCreateDirectTripRequest() {

        // Act
        TripRequest request = TripRequest.direct(
                ID,
                PICKUP,
                DESTINATION
        );

        // Assert
        assertEquals(ID, request.requestId());
        assertEquals(PICKUP, request.pickupNodeId());
        assertEquals(DESTINATION, request.destinationNodeId());
        assertTrue(request.stops().isEmpty());
        assertTrue(request.constraints().isEmpty());
    }

    @Test
    void shouldCreateTripWithIntermediateStops() {

        // Arrange
        List<Long> stops = List.of(A, B, C);

        List<StopOrder> constraints = List.of(
                new StopOrder(A, C)
        );

        // Act
        TripRequest request = new TripRequest(
                ID,
                PICKUP,
                DESTINATION,
                stops,
                constraints
        );

        // Assert
        assertEquals(stops, request.stops());
        assertEquals(constraints, request.constraints());
    }

    @Test
    void shouldCreateOrderedTripRequest() {

        // Act
        TripRequest request = TripRequest.ordered(
                ID,
                PICKUP,
                DESTINATION,
                List.of(A, B, C)
        );

        // Assert
        assertEquals(
                List.of(A, B, C),
                request.stops()
        );

        assertEquals(
                List.of(
                        new StopOrder(A, B),
                        new StopOrder(B, C)
                ),
                request.constraints()
        );
    }

    @Test
    void shouldRejectNullRequestId() {

        assertThrows(
                NullPointerException.class,
                () -> TripRequest.direct(
                        null,
                        PICKUP,
                        DESTINATION
                )
        );
    }

    @Test
    void shouldRejectMoreThanThreeIntermediateStops() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new TripRequest(
                        ID,
                        PICKUP,
                        DESTINATION,
                        List.of(A, B, C, D),
                        List.of()
                )
        );
    }

    @Test
    void shouldRejectDuplicateStops() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new TripRequest(
                        ID,
                        PICKUP,
                        DESTINATION,
                        List.of(A, B, A),
                        List.of()
                )
        );
    }

    @Test
    void shouldRejectConstraintReferringToUnknownStop() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new TripRequest(
                        ID,
                        PICKUP,
                        DESTINATION,
                        List.of(A, B),
                        List.of(new StopOrder(A, C))
                )
        );
    }

    @Test
    void shouldDefensivelyCopyStopsAndConstraints() {

        // Arrange
        List<Long> stops = new ArrayList<>(
                List.of(A, B)
        );

        List<StopOrder> constraints = new ArrayList<>(
                List.of(new StopOrder(A, B))
        );

        TripRequest request = new TripRequest(
                ID,
                PICKUP,
                DESTINATION,
                stops,
                constraints
        );

        // Act
        stops.add(C);
        constraints.clear();

        // Assert
        assertEquals(
                List.of(A, B),
                request.stops()
        );

        assertEquals(
                List.of(new StopOrder(A, B)),
                request.constraints()
        );
    }

    @Test
    void shouldExposeImmutableStopsAndConstraints() {

        // Arrange
        TripRequest request = new TripRequest(
                ID,
                PICKUP,
                DESTINATION,
                List.of(A, B),
                List.of(new StopOrder(A, B))
        );

        // Act & Assert
        assertThrows(
                UnsupportedOperationException.class,
                () -> request.stops().add(C)
        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> request.constraints().clear()
        );
    }
}
