package application;



import model.city.AStar;
import model.city.Node;
import model.city.RoadNetwork;
import model.request.GeographicalTransportationRequest;
import model.request.RequestId;
import model.taxi.Taxi;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GeographicalTaxiRequestServiceTest {

    private static final long A = 1L;
    private static final long B = 2L;
    private static final long C = 3L;
    private static final long UNKNOWN = 999L;

    private Taxi taxi;
    private RoadNetwork roadNetwork;
    private AStar aStar;

    private GeographicalTaxiRequestDispatcher dispatcher;
    private GeographicalTaxiRequestService service;

    @BeforeEach
    void setUp() {

        roadNetwork = new RoadNetwork(
                Map.of(
                        A, new Node(A, 44.0, 12.0),
                        B, new Node(B, 44.0, 12.001),
                        C, new Node(C, 44.0, 12.002)
                )
        );

        roadNetwork.addEdge(A, B, 100.0);
        roadNetwork.addEdge(B, C, 100.0);

        taxi = new Taxi(A);

        aStar = mock(AStar.class);

        dispatcher = mock(
                GeographicalTaxiRequestDispatcher.class
        );

        service = new GeographicalTaxiRequestService(
                roadNetwork,
                taxi,
                aStar,
                dispatcher
        );
    }
    @Test
    void shouldReturnFalseWhenDispatcherFails() {

        // Arrange
        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        B,
                        C
                );

        when(dispatcher.dispatch(request))
                .thenReturn(false);

        // Act
        boolean result = service.processRequest(request);

        // Assert
        assertFalse(result);

        verify(dispatcher).dispatch(request);

        assertTrue(taxi.isAvailable());
        assertTrue(taxi.getCurrentRequest().isEmpty());
    }
    @Test
    void shouldRejectSubmissionWithUnknownPickupNode() {

        // Arrange
        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        UNKNOWN,
                        C
                );

        // Act
        boolean result = service.processRequest(request);

        // Assert
        assertFalse(result);

        verifyNoInteractions(dispatcher);
        verifyNoInteractions(aStar);

        assertTrue(taxi.getCurrentRequest().isEmpty());
    }
    @Test
    void shouldRejectSubmissionWithUnknownDestinationNode() {

        // Arrange
        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        B,
                        UNKNOWN
                );

        // Act
        boolean result = service.processRequest(request);

        // Assert
        assertFalse(result);

        verifyNoInteractions(dispatcher);
        verifyNoInteractions(aStar);

        assertTrue(taxi.getCurrentRequest().isEmpty());
    }
    @Test
    void shouldDispatchNewRequestWithoutChangingExistingCommitment() {

        // Arrange
        GeographicalTransportationRequest originalRequest =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        B,
                        C
                );

        assertTrue(taxi.acceptRequest(originalRequest));

        GeographicalTransportationRequest newRequest =
                new GeographicalTransportationRequest(
                        new RequestId("request-2"),
                        A,
                        B
                );

        when(dispatcher.dispatch(newRequest))
                .thenReturn(true);

        // Act
        boolean result = service.processRequest(newRequest);

        // Assert
        assertTrue(result);

        verify(dispatcher).dispatch(newRequest);
        verifyNoInteractions(aStar);

        assertEquals(
                Optional.of(originalRequest),
                taxi.getCurrentRequest()
        );

        assertFalse(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
    }
}
