package application.request;


import model.network.Route;
import model.network.RouteSegment;
import model.time.Timer;
import model.trip.RequestId;
import model.network.RoadNetworkService;
import model.taxi.Taxi;
import model.taxi.TaxiSnapshot;

import model.trip.TripRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GeographicalTaxiRequestServiceTest {

    private static final long A = 1L;
    private static final long B = 2L;
    private static final long C = 3L;

    private static final TripRequest REQUEST =
            new TripRequest(
                    new RequestId("request-1"),
                    B,
                    C,
                    List.of(),
                    List.of()
            );

    private static final TripRequest SECOND_REQUEST =
            new TripRequest(
                    new RequestId("request-2"),
                    A,
                    B,
                    List.of(),
                    List.of()
            );

    private Taxi taxi;
    private RoadNetworkService roadNetworkService;
    private GeographicalTaxiRequestDispatcher dispatcher;
    private GeographicalTaxiRequestService service;

    @BeforeEach
    void setUp() {

        taxi = new Taxi(A);

        roadNetworkService =
                mock(RoadNetworkService.class);

        dispatcher =
                mock(GeographicalTaxiRequestDispatcher.class);

        service = new GeographicalTaxiRequestService(
                roadNetworkService,
                taxi,
                new Timer(15.0),
                dispatcher
        );
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldReturnDispatcherResultWithoutAcceptingRequest(
            boolean dispatchResult
    ) {

        // Arrange
        when(roadNetworkService.isRequestFeasible(A, REQUEST))
                .thenReturn(true);

        when(dispatcher.dispatch(REQUEST))
                .thenReturn(dispatchResult);

        TaxiSnapshot originalSnapshot = taxi.getSnapshot();

        // Act
        boolean result = service.processRequest(REQUEST);

        // Assert
        assertEquals(dispatchResult, result);

        verify(roadNetworkService)
                .isRequestFeasible(A, REQUEST);

        verify(dispatcher).dispatch(REQUEST);

        assertEquals(originalSnapshot, taxi.getSnapshot());
    }

    @Test
    void shouldRejectGeographicallyInfeasibleRequest() {

        // Arrange
        when(roadNetworkService.isRequestFeasible(A, REQUEST))
                .thenReturn(false);

        TaxiSnapshot originalSnapshot = taxi.getSnapshot();

        // Act
        boolean result = service.processRequest(REQUEST);

        // Assert
        assertFalse(result);

        verify(roadNetworkService)
                .isRequestFeasible(A, REQUEST);

        verifyNoInteractions(dispatcher);

        assertEquals(originalSnapshot, taxi.getSnapshot());
    }

    @Test
    void shouldRejectRequestWhileTaxiIsMoving() {

        // Arrange
        assertTrue(taxi.startRoute(
                new Route(List.of(
                        new RouteSegment(A, B, 100.0)
                ))
        ));

        assertTrue(taxi.isAvailable());

        TaxiSnapshot originalSnapshot = taxi.getSnapshot();

        // Act
        boolean result = service.processRequest(REQUEST);

        // Assert
        assertFalse(result);

        verifyNoInteractions(roadNetworkService, dispatcher);

        assertEquals(originalSnapshot, taxi.getSnapshot());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldRejectRequestWhileTaxiIsCommitted(
            boolean moving
    ) {

        // Arrange
        assertTrue(taxi.acceptRequest(REQUEST));

        if (moving) {
            assertTrue(taxi.startRoute(
                    new Route(List.of(
                            new RouteSegment(A, B, 100.0)
                    ))
            ));
        }

        TaxiSnapshot originalSnapshot = taxi.getSnapshot();

        // Act
        boolean result = service.processRequest(SECOND_REQUEST);

        // Assert
        assertFalse(result);

        verifyNoInteractions(roadNetworkService, dispatcher);

        assertEquals(originalSnapshot, taxi.getSnapshot());
    }

    @Test
    void shouldDispatchMultipleFeasibleRequestsWithoutCommitting() {

        // Arrange
        when(roadNetworkService.isRequestFeasible(A, REQUEST))
                .thenReturn(true);

        when(roadNetworkService.isRequestFeasible(A, SECOND_REQUEST))
                .thenReturn(true);

        when(dispatcher.dispatch(REQUEST))
                .thenReturn(true);

        when(dispatcher.dispatch(SECOND_REQUEST))
                .thenReturn(true);

        TaxiSnapshot originalSnapshot = taxi.getSnapshot();

        // Act
        assertTrue(service.processRequest(REQUEST));
        assertTrue(service.processRequest(SECOND_REQUEST));

        // Assert
        verify(roadNetworkService)
                .isRequestFeasible(A, REQUEST);

        verify(roadNetworkService)
                .isRequestFeasible(A, SECOND_REQUEST);

        verify(dispatcher).dispatch(REQUEST);
        verify(dispatcher).dispatch(SECOND_REQUEST);

        assertEquals(originalSnapshot, taxi.getSnapshot());
        assertTrue(taxi.isAvailable());
    }
}