package infra.bootstrap;



import infra.view.SimulationWindow;
import model.city.RoadNetwork;
import model.taxi.Movement;
import model.taxi.Taxi;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;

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
            new SimulationBootstrap();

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
    void shouldWireMovementServiceToTaxiAndClock()
            throws Exception {

        try (SimulationRuntime runtime = initialize()) {

            // Arrange
            runtime.movementService()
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
                                         TICK_INTERVAL
                                 )) {
                        fail("Initialization should have failed");
                    }
                }
        );
    }

    private SimulationRuntime initialize() throws Exception {

        return bootstrap.initialize(
                MAP_RESOURCE,
                INITIAL_NODE,
                TAXI_SPEED,
                TICK_INTERVAL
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
                            onUserClose
                    )
            );

            // Assert
            assertSame(failure, actualFailure);
        }
    }

}
