package infra.bootstrap;

import application.demand.DemandScheduleProvider;

import infra.demand.DemandScenarios;
import infra.demand.ScriptedDemandScheduleProvider;
import infra.view.SimulationWindow;

import jason.asSemantics.Message;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.infra.local.BaseLocalMAS;
import jason.infra.local.LocalAgArch;

import model.network.RoadNetwork;
import model.taxi.Movement;
import model.taxi.Taxi;
import model.trip.TripRequest;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.List;

import static integration.support.SimulationTestDefaults.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SimulationBootstrapTest {

    private static final String MAP_RESOURCE =
            "/filtered_map.osm";

    private static final long INITIAL_NODE =
            9168219141L;

    private static final long DESTINATION_NODE =
            2400707716L;

    private static final double TAXI_SPEED = 10.0;

    private static final long TICK_INTERVAL = 50;

    private final SimulationBootstrap bootstrap =
            new SimulationBootstrap()
                    .withTripEstimation();

    @Test
    void shouldInitializeSimulationWithRealRoadNetwork()
            throws Exception {

        try (SimulationRuntime runtime = initialize()) {

            assertTrue(
                    runtime.roadNetwork().getNodeCount() > 0
            );

            assertTrue(
                    runtime.roadNetwork().getEdgeCount() > 0
            );

            assertNotNull(
                    runtime.roadNetwork().getNode(INITIAL_NODE)
            );

            assertEquals(
                    INITIAL_NODE,
                    runtime.taxi().getCurrentNode()
            );

            assertFalse(runtime.taxi().isMoving());

            assertEquals(
                    0.0,
                    runtime.clock().getCurrentTime(),
                    0.000001
            );
        }
    }

    @Test
    void shouldWireTransportationServiceToTaxiAndClock()
            throws Exception {

        try (SimulationRuntime runtime = initialize()) {

            // Arrange
            runtime.transportationService()
                    .startRoute(List.of(
                            runtime.taxi().getCurrentNode(),
                            DESTINATION_NODE
                    ));

            Movement movement = runtime.taxi()
                    .getActiveMovement()
                    .orElseThrow();

            double travelTime =
                    movement.totalDistance() / TAXI_SPEED;

            // Act
            runtime.clock().tick(travelTime * 0.5);

            // Assert
            assertEquals(
                    0.5,
                    runtime.taxi()
                            .getActiveMovement()
                            .orElseThrow()
                            .progress(),
                    0.000001
            );
        }
    }

    @Test
    void shouldRejectUnknownInitialNode() {

        assertThrows(
                IllegalArgumentException.class,
                () -> {
                    try (SimulationRuntime ignored =
                                 bootstrap.initialize(
                                         MAP_RESOURCE,
                                         -1L,
                                         TAXI_SPEED,
                                         TICK_INTERVAL,
                                         DEFAULT_TIMER_DEADLINE,
                                         DEFAULT_FARE_POLICY,
                                         EMPTY_DEMAND_PROVIDER
                                 )) {

                        fail("Initialization should have failed");
                    }
                }
        );
    }

    @Test
    void shouldInitializeWithoutCreatingWindow()
            throws Exception {

        try (MockedStatic<SimulationWindow> windowFactory =
                     mockStatic(SimulationWindow.class)) {

            try (SimulationRuntime runtime = initialize()) {

                // Assert
                windowFactory.verifyNoInteractions();

                assertEquals(
                        0.0,
                        runtime.clock().getCurrentTime(),
                        0.000001
                );
            }
        }
    }

    @Test
    void shouldWireWindowToSimulationClock()
            throws Exception {

        // Arrange
        SimulationWindow window =
                mock(SimulationWindow.class);

        Runnable onUserClose = () -> {};

        try (MockedStatic<SimulationWindow> windowFactory =
                     mockStatic(SimulationWindow.class)) {

            windowFactory.when(
                    () -> SimulationWindow.create(
                            any(RoadNetwork.class),
                            any(Taxi.class),
                            same(onUserClose)
                    )
            ).thenReturn(window);

            try (SimulationRuntime runtime =
                         bootstrap.initializeWithView(
                                 MAP_RESOURCE,
                                 INITIAL_NODE,
                                 TAXI_SPEED,
                                 TICK_INTERVAL,
                                 DEFAULT_TIMER_DEADLINE,
                                 DEFAULT_FARE_POLICY,
                                 EMPTY_DEMAND_PROVIDER,
                                 onUserClose
                         )) {

                // Verify correct dependency construction
                windowFactory.verify(
                        () -> SimulationWindow.create(
                                runtime.roadNetwork(),
                                runtime.taxi(),
                                onUserClose
                        )
                );

                // Initialization must not show the window
                verifyNoInteractions(window);

                // Act
                runtime.clock().tick(0.5);

                // Assert
                verify(window).requestRepaint();
                verify(window, never()).show();
            }

            verify(window).close();
        }
    }

    @Test
    void shouldPropagateWindowCreationFailure() {

        // Arrange
        Runnable onUserClose = () -> {};

        RuntimeException failure =
                new IllegalStateException(
                        "Window initialization failed"
                );

        try (MockedStatic<SimulationWindow> windowFactory =
                     mockStatic(SimulationWindow.class)) {

            windowFactory.when(
                    () -> SimulationWindow.create(
                            any(RoadNetwork.class),
                            any(Taxi.class),
                            same(onUserClose)
                    )
            ).thenThrow(failure);

            // Act
            RuntimeException actualFailure = assertThrows(
                    RuntimeException.class,
                    () -> bootstrap.initializeWithView(
                            MAP_RESOURCE,
                            INITIAL_NODE,
                            TAXI_SPEED,
                            TICK_INTERVAL,
                            DEFAULT_TIMER_DEADLINE,
                            DEFAULT_FARE_POLICY,
                            EMPTY_DEMAND_PROVIDER,
                            onUserClose
                    )
            );

            // Assert
            assertSame(failure, actualFailure);
        }
    }

    @Test
    void shouldWireDemandReplayServiceToSimulationClock()
            throws Exception {

        // Arrange
        DemandScheduleProvider provider =
                spy(
                        new ScriptedDemandScheduleProvider(
                                DemandScenarios.basicTransportation()
                        )
                );

        BaseLocalMAS runner = mock(BaseLocalMAS.class);
        LocalAgArch taxiAgent = mock(LocalAgArch.class);

        when(runner.getAg("taxi")).thenReturn(taxiAgent);
        when(taxiAgent.isRunning()).thenReturn(true);

        try (MockedStatic<BaseLocalMAS> mockedMAS =
                     mockStatic(BaseLocalMAS.class)) {

            mockedMAS.when(BaseLocalMAS::getRunner)
                    .thenReturn(runner);

            try (SimulationRuntime runtime =
                         bootstrap.initialize(
                                 MAP_RESOURCE,
                                 INITIAL_NODE,
                                 TAXI_SPEED,
                                 TICK_INTERVAL,
                                 DEFAULT_TIMER_DEADLINE,
                                 DEFAULT_FARE_POLICY,
                                 provider
                         )) {

                verify(provider, times(1)).load();

                // 1. Before release time

                runtime.clock().tick(4.0);

                verify(taxiAgent, never())
                        .receiveMsg(any(Message.class));

                // 2. Reach scheduled release time

                runtime.clock().tick(1.0);

                ArgumentCaptor<Message> captor =
                        ArgumentCaptor.forClass(Message.class);

                verify(taxiAgent, times(2))
                        .receiveMsg(captor.capture());

                List<Message> messages = captor.getAllValues();

                TripRequest expectedRequest =
                        DemandScenarios.basicTransportation()
                                .getFirst()
                                .request();

                // 3. Verify transportation request

                Literal expectedContent = ASSyntax.createLiteral(
                        "request_transportation",
                        ASSyntax.createString(
                                expectedRequest.requestId().id()
                        ),
                        ASSyntax.createNumber(
                                expectedRequest.pickupNodeId()
                        ),
                        ASSyntax.createNumber(
                                expectedRequest.destinationNodeId()
                        )
                );

                Message requestMessage = messages.get(0);

                assertEquals(
                        "taxi_service",
                        requestMessage.getSender()
                );

                assertEquals(
                        expectedContent,
                        requestMessage.getPropCont()
                );

                // 4. Verify corresponding trip estimate

                Message estimateMessage = messages.get(1);

                assertEquals(
                        "taxi_service",
                        estimateMessage.getSender()
                );

                Literal estimateContent =
                        (Literal) estimateMessage.getPropCont();

                assertEquals(
                        "request_estimate",
                        estimateContent.getFunctor()
                );

                assertEquals(3, estimateContent.getArity());

                assertEquals(
                        ASSyntax.createString(
                                expectedRequest.requestId().id()
                        ),
                        estimateContent.getTerm(0)
                );

                // 5. Verify neither message is dispatched again

                runtime.clock().tick(1.0);

                verify(taxiAgent, times(2))
                        .receiveMsg(any(Message.class));

                verify(provider, times(1)).load();
            }
        }
    }

    @Test
    void shouldInitializeWithoutAutomaticDemandWhenScheduleIsEmpty()
            throws Exception {

        try (MockedStatic<BaseLocalMAS> mockedMAS =
                     mockStatic(BaseLocalMAS.class)) {

            try (SimulationRuntime runtime =
                         bootstrap.initialize(
                                 MAP_RESOURCE,
                                 INITIAL_NODE,
                                 TAXI_SPEED,
                                 TICK_INTERVAL,
                                 DEFAULT_TIMER_DEADLINE,
                                 DEFAULT_FARE_POLICY,
                                 EMPTY_DEMAND_PROVIDER
                         )) {

                // Act
                runtime.clock().tick(3600.0);

                // Assert
                mockedMAS.verifyNoInteractions();

                assertTrue(runtime.taxi().isAvailable());

                assertTrue(
                        runtime.taxi()
                                .getCurrentRequest()
                                .isEmpty()
                );
            }
        }
    }

    // Runtime initialization helper

    private SimulationRuntime initialize() throws Exception {

        return bootstrap.initialize(
                MAP_RESOURCE,
                INITIAL_NODE,
                TAXI_SPEED,
                TICK_INTERVAL,
                DEFAULT_TIMER_DEADLINE,
                DEFAULT_FARE_POLICY,
                EMPTY_DEMAND_PROVIDER
        );
    }
}