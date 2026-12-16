package model.service;



import model.city.AStar;
import model.city.Node;
import model.city.RoadNetwork;
import model.request.GeographicalTransportationRequest;
import model.request.RequestId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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

    private GeographicalTransportationRequest createRequest(
            long pickup,
            long destination
    ) {
        return new GeographicalTransportationRequest(
                new RequestId("request-1"),
                pickup,
                destination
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
}
