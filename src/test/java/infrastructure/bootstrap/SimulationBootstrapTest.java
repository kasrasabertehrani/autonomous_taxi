package infrastructure.bootstrap;



import infrastructure.bootstrap.SimulationBootstrap;
import infrastructure.bootstrap.SimulationRuntime;
import model.taxi.Movement;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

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
            assertTrue(
                    runtime.movementService()
                            .startMovement(DESTINATION_NODE)
            );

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
}
