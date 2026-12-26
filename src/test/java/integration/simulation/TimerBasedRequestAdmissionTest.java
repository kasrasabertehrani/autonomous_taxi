package integration.simulation;

import infra.bootstrap.SimulationBootstrap;
import infra.bootstrap.SimulationRuntime;

import jason.asSemantics.Message;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.infra.local.BaseLocalMAS;
import jason.infra.local.LocalAgArch;

import model.demand.DemandSchedule;
import model.demand.ScheduledRequest;
import model.trip.RequestId;
import model.trip.TripRequest;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Optional;

import static integration.support.SimulationTestDefaults.DEFAULT_FARE_POLICY;
import static integration.support.SimulationTestDefaults.EMPTY_DEMAND_PROVIDER;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TimerBasedRequestAdmissionTest {

    private static final String MAP_RESOURCE =
            "/filtered_map.osm";

    private static final long A = 9168219141L;
    private static final long B = 2400707716L;
    private static final long C = 1455212850L;

    private static final double TAXI_SPEED = 10.0;
    private static final long TICK_INTERVAL = 100L;
    private static final double TIMER_DEADLINE = 10.0;

    private MockedStatic<BaseLocalMAS> mas;
    private LocalAgArch taxiAgent;

    @BeforeEach
    void setUp() {

        mas = mockStatic(BaseLocalMAS.class);

        BaseLocalMAS runner = mock(BaseLocalMAS.class);

        taxiAgent = mock(LocalAgArch.class);

        mas.when(BaseLocalMAS::getRunner)
                .thenReturn(runner);

        when(runner.getAg("taxi"))
                .thenReturn(taxiAgent);

        when(taxiAgent.isRunning())
                .thenReturn(true);
    }

    @AfterEach
    void tearDown() {

        if (mas != null) {
            mas.close();
        }
    }

    @Test
    void shouldDispatchRequestWhileTimerIsReady()
            throws Exception {

        try (SimulationRuntime runtime = createRuntime()) {

            // Arrange
            assertTrue(runtime.timerService().isReady());

            // Act
            boolean result = runtime.requestService()
                    .processRequest(createRequest("request-1"));

            // Assert
            assertTrue(result);

            verifyRequestDispatches(1);

            // The request service must not start the timer
            assertTrue(runtime.timerService().isReady());
        }
    }

    @Test
    void shouldDispatchRequestWhileTimerIsRunning()
            throws Exception {

        try (SimulationRuntime runtime = createRuntime()) {

            // Arrange
            assertTrue(runtime.timerService().startTimer());

            runtime.clock().tick(5.0);

            assertTrue(runtime.timerService().isRunning());

            // Act
            boolean result = runtime.requestService()
                    .processRequest(createRequest("request-1"));

            // Assert
            assertTrue(result);

            verifyRequestDispatches(1);
        }
    }

    @Test
    void shouldRejectRequestAfterTimerExpires()
            throws Exception {

        try (SimulationRuntime runtime = createRuntime()) {

            // Arrange
            assertTrue(runtime.timerService().startTimer());

            runtime.clock().tick(TIMER_DEADLINE);

            assertTrue(runtime.timerService().isCompleted());
            assertTrue(runtime.taxi().isAvailable());

            // Act
            boolean result = runtime.requestService()
                    .processRequest(createRequest("request-1"));

            // Assert
            assertFalse(result);

            verifyRequestDispatches(0);
        }
    }

    @Test
    void shouldRejectRequestWhenTimerIsClosed()
            throws Exception {

        try (SimulationRuntime runtime = createRuntime()) {

            // Arrange
            assertTrue(runtime.timerService().startTimer());

            runtime.timerService().closeTimer();

            assertTrue(runtime.timerService().isClosed());

            // Act
            boolean result = runtime.requestService()
                    .processRequest(createRequest("request-1"));

            // Assert
            assertFalse(result);

            verifyRequestDispatches(0);
        }
    }

    @Test
    void shouldDispatchRequestAgainAfterTimerReset()
            throws Exception {

        try (SimulationRuntime runtime = createRuntime()) {

            // Arrange
            assertTrue(runtime.timerService().startTimer());

            runtime.clock().tick(TIMER_DEADLINE);

            assertTrue(runtime.timerService().isCompleted());

            runtime.timerService().resetTimer();

            // Act
            boolean result = runtime.requestService()
                    .processRequest(createRequest("request-1"));

            // Assert
            assertTrue(result);
            assertTrue(runtime.timerService().isReady());

            verifyRequestDispatches(1);
        }
    }

    @Test
    void shouldAllowAcceptanceOfCollectedRequestAfterExpiration()
            throws Exception {

        try (SimulationRuntime runtime = createRuntime()) {

            // Arrange
            TripRequest request =
                    createRequest("request-1");

            assertTrue(
                    runtime.requestService()
                            .processRequest(request)
            );

            assertTrue(runtime.timerService().startTimer());

            runtime.clock().tick(TIMER_DEADLINE);

            assertTrue(runtime.timerService().isCompleted());

            // Act
            boolean accepted = runtime.requestService()
                    .acceptRequest(request);

            // Assert
            assertTrue(accepted);
            assertFalse(runtime.taxi().isAvailable());

            assertEquals(
                    Optional.of(request),
                    runtime.taxi().getCurrentRequest()
            );
        }
    }

    @Test
    void shouldRejectDemandReleasedAtAndAfterDeadline()
            throws Exception {

        // Arrange
        DemandSchedule schedule = new DemandSchedule(
                List.of(
                        new ScheduledRequest(
                                9.0,
                                createRequest("request-1")
                        ),
                        new ScheduledRequest(
                                10.0,
                                createRequest("request-2")
                        ),
                        new ScheduledRequest(
                                11.0,
                                createRequest("request-3")
                        )
                )
        );

        try (SimulationRuntime runtime =
                     new SimulationBootstrap()
                             .withTripEstimation()
                             .initialize(
                                     MAP_RESOURCE,
                                     A,
                                     TAXI_SPEED,
                                     TICK_INTERVAL,
                                     TIMER_DEADLINE,
                                     DEFAULT_FARE_POLICY,
                                     () -> schedule
                             )) {

            assertTrue(runtime.timerService().startTimer());

            // 1. Before deadline

            runtime.clock().tick(9.0);

            assertTrue(runtime.timerService().isRunning());

            verifyRequestDispatches(1);

            // 2. Exactly at deadline

            runtime.clock().tick(1.0);

            assertTrue(runtime.timerService().isCompleted());

            verifyRequestDispatches(1);

            // 3. After deadline

            runtime.clock().tick(1.0);

            verifyRequestDispatches(1);

            // 4. Verify all dispatched messages

            ArgumentCaptor<Message> captor =
                    ArgumentCaptor.forClass(Message.class);

            verify(taxiAgent, times(3))
                    .receiveMsg(captor.capture());

            List<Message> messages = captor.getAllValues();

            // First message: transportation request

            assertTrue(isTaxiMessage(
                    messages.getFirst(),
                    "request_transportation"
            ));

            Literal request =
                    (Literal) messages.get(0).getPropCont();

            assertEquals(
                    ASSyntax.createString("request-1"),
                    request.getTerm(0)
            );

            // Second message: corresponding trip estimate

            assertTrue(isTaxiMessage(
                    messages.get(1),
                    "request_estimate"
            ));

            Literal estimate =
                    (Literal) messages.get(1).getPropCont();

            assertEquals(
                    ASSyntax.createString("request-1"),
                    estimate.getTerm(0)
            );

            // Third message: timer expiration

            assertEquals(
                    "timer_service",
                    messages.get(2).getSender()
            );

            assertEquals(
                    ASSyntax.parseLiteral("timer_expired"),
                    messages.get(2).getPropCont()
            );
        }
    }

    // Helper methods

    private SimulationRuntime createRuntime()
            throws Exception {

        return new SimulationBootstrap()
                .withTripEstimation()
                .initialize(
                        MAP_RESOURCE,
                        A,
                        TAXI_SPEED,
                        TICK_INTERVAL,
                        TIMER_DEADLINE,
                        DEFAULT_FARE_POLICY,
                        EMPTY_DEMAND_PROVIDER
                );
    }

    private TripRequest createRequest(String id) {

        return TripRequest.direct(
                new RequestId(id),
                B,
                C
        );
    }

    private void verifyRequestDispatches(int expected) {

        verify(taxiAgent, times(expected))
                .receiveMsg(argThat(message ->
                        isTaxiMessage(
                                message,
                                "request_transportation"
                        )
                ));

        verify(taxiAgent, times(expected))
                .receiveMsg(argThat(message ->
                        isTaxiMessage(
                                message,
                                "request_estimate"
                        )
                ));
    }

    private boolean isTaxiMessage(
            Message message,
            String functor
    ) {

        if (message == null
                || !"taxi_service".equals(message.getSender())) {
            return false;
        }

        Object content = message.getPropCont();

        return content instanceof Literal literal
                && functor.equals(literal.getFunctor());
    }
}