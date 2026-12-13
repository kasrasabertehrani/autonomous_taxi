
package application;

import model.city.AStar;
import model.city.Node;
import model.city.RoadNetwork;
import model.request.GeographicalTransportationRequest;
import model.request.RequestId;
import model.taxi.Taxi;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GeographicalTaxiRequestServiceTest {

    private static final long A = 1L;
    private static final long B = 2L;
    private static final long C = 3L;

    private static final GeographicalTransportationRequest REQUEST =
            new GeographicalTransportationRequest(
                    new RequestId("request-1"),
                    B,
                    C
            );

    private Taxi taxi;
    private AStar aStar;
    private GeographicalTaxiRequestDispatcher dispatcher;
    private GeographicalTaxiRequestService service;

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

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldReturnDispatcherResultWithoutAcceptingRequest(
            boolean dispatchResult
    ) {

        // Arrange
        when(dispatcher.dispatch(REQUEST))
                .thenReturn(dispatchResult);

        // Act
        boolean result = service.processRequest(REQUEST);

        // Assert
        assertEquals(dispatchResult, result);

        verify(dispatcher).dispatch(REQUEST);
        verifyNoInteractions(aStar);

        assertTrue(taxi.isAvailable());
        assertTrue(taxi.getCurrentRequest().isEmpty());
        assertFalse(taxi.hasPassenger());
        assertFalse(taxi.isMoving());
    }

    @ParameterizedTest
    @CsvSource({
            "999, 3",
            "2, 999",
            "999, 998"
    })
    void shouldRejectSubmissionWithUnknownNode(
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
        boolean result = service.processRequest(request);

        // Assert
        assertFalse(result);

        verifyNoInteractions(dispatcher);
        verifyNoInteractions(aStar);

        assertTrue(taxi.getCurrentRequest().isEmpty());
        assertTrue(taxi.isAvailable());
    }

    @Test
    void shouldDispatchNewRequestWithoutChangingExistingCommitment() {

        // Arrange
        assertTrue(taxi.acceptRequest(REQUEST));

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
                Optional.of(REQUEST),
                taxi.getCurrentRequest()
        );

        assertFalse(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
    }
}
