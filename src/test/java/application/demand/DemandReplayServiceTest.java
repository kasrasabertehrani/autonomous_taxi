package application.demand;

import application.clock.SimulationClock;
import application.request.GeographicalTaxiRequestService;

import model.demand.DemandSchedule;
import model.demand.ScheduledRequest;
import model.request.RequestId;
import model.trip.TripRequest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.List;

import static org.mockito.Mockito.*;

class DemandReplayServiceTest {

    private static final long A = 101L;
    private static final long B = 102L;
    private static final long C = 103L;

    private static final TripRequest REQUEST_1 =
            TripRequest.direct(
                    new RequestId("request-1"),
                    A,
                    B
            );

    private static final TripRequest REQUEST_2 =
            TripRequest.direct(
                    new RequestId("request-2"),
                    B,
                    C
            );

    private static final TripRequest REQUEST_3 =
            TripRequest.direct(
                    new RequestId("request-3"),
                    A,
                    C
            );

    private SimulationClock clock;
    private GeographicalTaxiRequestService requestService;

    @BeforeEach
    void setUp() {

        clock = new SimulationClock();

        requestService =
                mock(GeographicalTaxiRequestService.class);
    }

    private void registerReplayService(
            ScheduledRequest... requests
    ) {

        DemandSchedule schedule =
                new DemandSchedule(List.of(requests));

        DemandReplayService replayService =
                new DemandReplayService(
                        schedule,
                        clock,
                        requestService
                );

        clock.addListener(replayService);
    }

    @Test
    void shouldNotReleaseRequestBeforeScheduledTime() {

        // Arrange
        registerReplayService(
                new ScheduledRequest(5.0, REQUEST_1)
        );

        // Act
        clock.tick(4.0);

        // Assert
        verifyNoInteractions(requestService);
    }

    @Test
    void shouldReleaseRequestAtScheduledTime() {

        // Arrange
        registerReplayService(
                new ScheduledRequest(5.0, REQUEST_1),
                new ScheduledRequest(10.0, REQUEST_2)
        );

        // Act
        clock.tick(5.0);

        // Assert
        verify(requestService)
                .processRequest(REQUEST_1);

        verifyNoMoreInteractions(requestService);
    }

    @Test
    void shouldReleaseAllDueRequestsInChronologicalOrder() {

        // Arrange
        registerReplayService(
                new ScheduledRequest(10.0, REQUEST_2),
                new ScheduledRequest(5.0, REQUEST_1),
                new ScheduledRequest(10.0, REQUEST_3)
        );

        // Act
        clock.tick(15.0);

        // Assert
        InOrder order = inOrder(requestService);

        order.verify(requestService)
                .processRequest(REQUEST_1);

        order.verify(requestService)
                .processRequest(REQUEST_2);

        order.verify(requestService)
                .processRequest(REQUEST_3);

        verifyNoMoreInteractions(requestService);
    }

    @Test
    void shouldNotReleaseRequestMoreThanOnce() {

        // Arrange
        registerReplayService(
                new ScheduledRequest(5.0, REQUEST_1)
        );

        // Act
        clock.tick(5.0);
        clock.tick(5.0);
        clock.tick(10.0);

        // Assert
        verify(requestService, times(1))
                .processRequest(REQUEST_1);

        verifyNoMoreInteractions(requestService);
    }

    @Test
    void shouldNotRetryRejectedRequests() {

        // Arrange
        registerReplayService(
                new ScheduledRequest(5.0, REQUEST_1),
                new ScheduledRequest(10.0, REQUEST_2)
        );

        when(requestService.processRequest(REQUEST_1))
                .thenReturn(false);

        when(requestService.processRequest(REQUEST_2))
                .thenReturn(true);

        // Act
        clock.tick(5.0);
        clock.tick(5.0);
        clock.tick(10.0);

        // Assert
        verify(requestService, times(1))
                .processRequest(REQUEST_1);

        verify(requestService, times(1))
                .processRequest(REQUEST_2);

        verifyNoMoreInteractions(requestService);
    }

    @Test
    void shouldReleaseRequestScheduledAtZeroOnFirstTick() {

        // Arrange
        registerReplayService(
                new ScheduledRequest(0.0, REQUEST_1)
        );

        verifyNoInteractions(requestService);

        // Act
        clock.tick(0.1);

        // Assert
        verify(requestService)
                .processRequest(REQUEST_1);
    }

    @Test
    void shouldHandleEmptyDemandSchedule() {

        // Arrange
        registerReplayService();

        // Act
        clock.tick(10.0);
        clock.tick(20.0);

        // Assert
        verifyNoInteractions(requestService);
    }

    @Test
    void shouldMaintainIndependentReplayProgress() {

        // Arrange
        DemandSchedule schedule = new DemandSchedule(
                List.of(
                        new ScheduledRequest(
                                5.0,
                                REQUEST_1
                        )
                )
        );

        SimulationClock secondClock =
                new SimulationClock();

        GeographicalTaxiRequestService secondRequestService =
                mock(GeographicalTaxiRequestService.class);

        DemandReplayService firstReplay =
                new DemandReplayService(
                        schedule,
                        clock,
                        requestService
                );

        DemandReplayService secondReplay =
                new DemandReplayService(
                        schedule,
                        secondClock,
                        secondRequestService
                );

        clock.addListener(firstReplay);
        secondClock.addListener(secondReplay);

        // Act
        clock.tick(5.0);

        // Assert
        verify(requestService)
                .processRequest(REQUEST_1);

        verifyNoInteractions(secondRequestService);

        // Act
        secondClock.tick(5.0);

        // Assert
        verify(secondRequestService)
                .processRequest(REQUEST_1);

        verifyNoMoreInteractions(
                requestService,
                secondRequestService
        );
    }
}