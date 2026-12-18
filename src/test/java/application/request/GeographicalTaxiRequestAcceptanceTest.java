
package application.request;

import model.city.*;
import model.request.GeographicalTransportationRequest;
import model.request.RequestId;
import model.service.RoadNetworkService;
import model.taxi.Movement;
import model.taxi.Taxi;
import model.taxi.TaxiStatus;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GeographicalTaxiRequestAcceptanceTest {

    private static final long A = 1L;
    private static final long B = 2L;
    private static final long C = 3L;
    private static final long D = 4L;

    private static final GeographicalTransportationRequest REQUEST =
            new GeographicalTransportationRequest(
                    new RequestId("request-1"),
                    B,
                    C
            );

    private Taxi taxi;
    private GeographicalTaxiRequestDispatcher dispatcher;
    private GeographicalTaxiRequestService service;

    @BeforeEach
    void setUp() {

        RoadNetwork roadNetwork = new RoadNetwork(
                Map.of(
                        A, new Node(A, 44.0, 12.0),
                        B, new Node(B, 44.0, 12.001),
                        C, new Node(C, 44.0, 12.002),
                        D, new Node(D, 44.001, 12.002)
                )
        );

        roadNetwork.addEdge(A, B, 100.0);
        roadNetwork.addEdge(B, C, 100.0);
        roadNetwork.addEdge(C, B, 100.0);
        roadNetwork.addEdge(D, C, 100.0);

        taxi = new Taxi(A, 10.0);

        dispatcher = mock(
                GeographicalTaxiRequestDispatcher.class
        );

        RoadNetworkService roadNetworkService =
                new RoadNetworkService(
                        roadNetwork,
                        new AStar(roadNetwork)
                );

        service = new GeographicalTaxiRequestService(
                roadNetworkService,
                taxi,
                dispatcher
        );
    }

    @AfterEach
    void verifyNoRequestDispatch() {
        verifyNoInteractions(dispatcher);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "Adjacent pickup, 2, 3",
            "Multi-segment route to pickup, 3, 2",
            "Taxi already at pickup, 1, 2"
    })
    void shouldAcceptFeasibleRequest(
            String scenario,
            long pickup,
            long destination
    ) {

        // Arrange
        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        pickup,
                        destination
                );

        // Act
        boolean result = service.acceptRequest(request);

        // Assert
        assertTrue(result);

        assertEquals(
                Optional.of(request),
                taxi.getCurrentRequest()
        );

        assertEquals(
                TaxiStatus.GOING_TO_PICKUP,
                taxi.getStatus()
        );

        assertFalse(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
        assertFalse(taxi.isMoving());

        assertEquals(A, taxi.getCurrentNode());
        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "Unknown pickup node, 999, 3",
            "Unknown destination node, 2, 999",
            "Both nodes unknown, 999, 998"
    })
    void shouldRejectRequestWithUnknownNode(
            String scenario,
            long pickup,
            long destination
    ) {

        // Arrange
        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        pickup,
                        destination
                );

        // Act
        boolean result = service.acceptRequest(request);

        // Assert
        assertFalse(result);
        assertTaxiRemainsAvailableAndStationary();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "Unreachable pickup, 4, 3",
            "Unreachable destination, 2, 4"
    })
    void shouldRejectGeographicallyInfeasibleRequest(
            String scenario,
            long pickup,
            long destination
    ) {

        // Arrange
        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        pickup,
                        destination
                );

        // Act
        boolean result = service.acceptRequest(request);

        // Assert
        assertFalse(result);
        assertTaxiRemainsAvailableAndStationary();
    }

    @Test
    void shouldRejectRequestAcceptanceWhileTaxiIsMoving() {

        // Arrange
        assertTrue(taxi.startRoute(
                new Route(List.of(
                        new RouteSegment(A, B, 100.0)
                ))
        ));

        assertFalse(taxi.advanceMovement(2.0));

        Movement originalMovement = taxi.getActiveMovement()
                .orElseThrow();

        assertTrue(taxi.isAvailable());

        // Act
        boolean result = service.acceptRequest(REQUEST);

        // Assert
        assertFalse(result);
        assertTrue(taxi.isAvailable());
        assertTrue(taxi.isMoving());
        assertFalse(taxi.hasPassenger());

        assertTrue(taxi.getCurrentRequest().isEmpty());

        assertEquals(
                Optional.of(originalMovement),
                taxi.getActiveMovement()
        );

        assertEquals(A, taxi.getCurrentNode());
        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }

    @Test
    void shouldRejectNewRequestWithoutReplacingExistingCommitment() {

        // Arrange
        assertTrue(taxi.acceptRequest(REQUEST));

        GeographicalTransportationRequest newRequest =
                new GeographicalTransportationRequest(
                        new RequestId("request-2"),
                        A,
                        B
                );

        // Act
        boolean result = service.acceptRequest(newRequest);

        // Assert
        assertFalse(result);

        assertEquals(
                Optional.of(REQUEST),
                taxi.getCurrentRequest()
        );

        assertEquals(
                TaxiStatus.GOING_TO_PICKUP,
                taxi.getStatus()
        );

        assertFalse(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
        assertFalse(taxi.isMoving());

        assertEquals(A, taxi.getCurrentNode());
    }

    private void assertTaxiRemainsAvailableAndStationary() {

        assertTrue(taxi.isAvailable());
        assertFalse(taxi.isMoving());
        assertFalse(taxi.hasPassenger());

        assertEquals(TaxiStatus.AVAILABLE, taxi.getStatus());
        assertEquals(A, taxi.getCurrentNode());

        assertTrue(taxi.getCurrentRequest().isEmpty());
        assertTrue(taxi.getActiveMovement().isEmpty());
        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }
}
