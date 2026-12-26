package application.request;

import application.estimation.TripEstimate;
import application.estimation.TripEstimationService;
import model.network.RoadNetworkService;
import model.taxi.Taxi;
import model.taxi.TaxiSnapshot;
import model.time.Timer;
import model.trip.RequestId;
import model.trip.TripRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GeographicalTaxiRequestEstimationTest {

    private static final long A = 1L;
    private static final long B = 2L;
    private static final long C = 3L;

    private static final RequestId ID =
            new RequestId("request-1");

    private static final TripRequest REQUEST =
            TripRequest.direct(ID, B, C);

    private static final TripEstimate ESTIMATE =
            new TripEstimate(
                    ID,
                    650L,
                    300.0,
                    5000.0,
                    3000.0,
                    2000.0
            );

    private Taxi taxi;
    private RoadNetworkService roadNetworkService;
    private TripEstimationService estimationService;
    private GeographicalTaxiRequestDispatcher dispatcher;

    private GeographicalTaxiRequestService service;

    @BeforeEach
    void setUp() {

        taxi = new Taxi(A);

        roadNetworkService =
                mock(RoadNetworkService.class);

        estimationService =
                mock(TripEstimationService.class);

        dispatcher =
                mock(GeographicalTaxiRequestDispatcher.class);

        service = new GeographicalTaxiRequestService(
                roadNetworkService,
                taxi,
                new Timer(15.0),
                dispatcher,
                estimationService
        );
    }

    @Test
    void shouldDispatchRequestTogetherWithItsEstimate() {

        // Arrange
        when(roadNetworkService.isRequestFeasible(A, REQUEST))
                .thenReturn(true);

        when(estimationService.estimate(A, REQUEST))
                .thenReturn(Optional.of(ESTIMATE));

        when(dispatcher.dispatch(REQUEST, ESTIMATE))
                .thenReturn(true);

        TaxiSnapshot originalSnapshot = taxi.getSnapshot();

        // Act
        boolean result = service.processRequest(REQUEST);

        // Assert
        assertTrue(result);

        InOrder order = inOrder(
                roadNetworkService,
                estimationService,
                dispatcher
        );

        order.verify(roadNetworkService)
                .isRequestFeasible(A, REQUEST);

        order.verify(estimationService)
                .estimate(A, REQUEST);

        order.verify(dispatcher)
                .dispatch(REQUEST, ESTIMATE);

        verify(dispatcher, never()).dispatch(REQUEST);

        assertEquals(originalSnapshot, taxi.getSnapshot());
    }

    @Test
    void shouldRejectRequestWhenEstimateIsUnavailable() {

        // Arrange
        when(roadNetworkService.isRequestFeasible(A, REQUEST))
                .thenReturn(true);

        when(estimationService.estimate(A, REQUEST))
                .thenReturn(Optional.empty());

        // Act
        boolean result = service.processRequest(REQUEST);

        // Assert
        assertFalse(result);

        verify(estimationService)
                .estimate(A, REQUEST);

        verifyNoInteractions(dispatcher);
    }

    @Test
    void shouldReturnFailureWhenDispatchFails() {

        // Arrange
        when(roadNetworkService.isRequestFeasible(A, REQUEST))
                .thenReturn(true);

        when(estimationService.estimate(A, REQUEST))
                .thenReturn(Optional.of(ESTIMATE));

        when(dispatcher.dispatch(REQUEST, ESTIMATE))
                .thenReturn(false);

        TaxiSnapshot originalSnapshot = taxi.getSnapshot();

        // Act
        boolean result = service.processRequest(REQUEST);

        // Assert
        assertFalse(result);

        verify(dispatcher)
                .dispatch(REQUEST, ESTIMATE);

        verify(dispatcher, never()).dispatch(REQUEST);

        assertEquals(originalSnapshot, taxi.getSnapshot());
    }

    @Test
    void shouldNotEstimateGeographicallyInfeasibleRequest() {

        // Arrange
        when(roadNetworkService.isRequestFeasible(A, REQUEST))
                .thenReturn(false);

        // Act
        boolean result = service.processRequest(REQUEST);

        // Assert
        assertFalse(result);

        verifyNoInteractions(
                estimationService,
                dispatcher
        );
    }

    @Test
    void shouldNotEstimateRequestWhileTaxiIsCommitted() {

        // Arrange
        assertTrue(taxi.acceptRequest(REQUEST));

        // Act
        boolean result = service.processRequest(REQUEST);

        // Assert
        assertFalse(result);

        verifyNoInteractions(
                roadNetworkService,
                estimationService,
                dispatcher
        );
    }
}