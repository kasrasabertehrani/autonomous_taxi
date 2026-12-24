package model.service;



import model.network.AStar;
import model.network.Node;
import model.network.RoadNetwork;
import model.network.RoadNetworkService;
import model.trip.RequestId;

import model.trip.TripRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RoadNetworkServiceTest {

    private static final long A = 1L;
    private static final long B = 2L;
    private static final long C = 3L;
    private static final long UNKNOWN = 999L;

    private RoadNetworkService service;

    @BeforeEach
    void setUp() {
        RoadNetwork roadNetwork = new RoadNetwork(
                Map.of(
                        A, new Node(A, 44.0, 12.0),
                        B, new Node(B, 44.0, 12.001),
                        C, new Node(C, 44.0, 12.002)
                )
        );

        roadNetwork.addEdge(A, B, 100.0);
        roadNetwork.addEdge(B, C, 100.0);

        service = new RoadNetworkService(
                roadNetwork,
                new AStar(roadNetwork)
        );
    }

    private TripRequest createRequest(long pickup, long destination) {
        return new TripRequest(
                new RequestId("request-1"),
                pickup,
                destination,
                List.of(),
                List.of()
        );
    }

    @Test
    void shouldRecognizeFeasibleRequest() {
        var request = createRequest(B, C);

        assertTrue(service.isRequestFeasible(A, request));
    }

    @Test
    void shouldRejectUnknownTaxiPosition() {
        var request = createRequest(B, C);

        assertFalse(
                service.isRequestFeasible(UNKNOWN, request)
        );
    }

    @Test
    void shouldRejectUnknownPickupLocation() {
        var request = createRequest(UNKNOWN, C);

        assertFalse(service.isRequestFeasible(A, request));
    }

    @Test
    void shouldRejectUnknownDestinationLocation() {
        var request = createRequest(B, UNKNOWN);

        assertFalse(service.isRequestFeasible(A, request));
    }

    @Test
    void shouldRejectUnreachablePickupLocation() {
        var request = createRequest(A, B);

        assertFalse(service.isRequestFeasible(C, request));
    }

    @Test
    void shouldRejectUnreachableDestinationLocation() {
        var request = createRequest(C, B);

        assertFalse(service.isRequestFeasible(A, request));
    }

    @Test
    void shouldRecognizeFeasibleRequestWhenTaxiIsAtPickup() {
        var request = createRequest(A, C);

        assertTrue(service.isRequestFeasible(A, request));
    }
    @Test
    void shouldRejectMultiStopRequestUntilSupported() {

        // Arrange
        TripRequest request = new TripRequest(
                new RequestId("request-1"),
                A,
                C,
                List.of(B),
                List.of()
        );

        // Act
        boolean result = service.isRequestFeasible(A, request);

        // Assert
        assertFalse(result);
    }
}
