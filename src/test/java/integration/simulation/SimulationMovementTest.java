package integration.simulation;
import application.clock.SimulationClock;
import application.transportation.TaxiTransportationService;
import infra.scheduler.SimulationScheduler;
import model.network.AStar;
import model.network.Node;
import model.network.RoadNetwork;
import model.network.RoadNetworkService;
import model.taxi.Movement;
import model.taxi.Taxi;
import model.taxi.TaxiPositionSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static integration.support.SimulationTestDefaults.DEFAULT_FARE_POLICY;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

class SimulationMovementTest {

    private static final long A = 101L;
    private static final long B = 102L;
    private static final long C = 103L;

    private SimulationClock clock;
    private TaxiTransportationService movementService;
    private Taxi taxi;

    @BeforeEach
    void setUp() {

        RoadNetwork roadNetwork = new RoadNetwork(
                Map.of(
                        A, new Node(A, 44.5110, 11.3470),
                        B, new Node(B, 44.5115, 11.3470),
                        C, new Node(C, 44.5120, 11.3470)
                )
        );

        roadNetwork.addEdge(A, B, 50.0);
        roadNetwork.addEdge(B, C, 30.0);

        taxi = new Taxi(A, 10.0);

        RoadNetworkService roadNetworkService =
                new RoadNetworkService(
                        roadNetwork,
                        new AStar(roadNetwork)
                );

        movementService = new TaxiTransportationService(
                roadNetworkService,
                taxi,
                DEFAULT_FARE_POLICY
        );
        clock = new SimulationClock();

        clock.addListener(movementService);
    }

    @Test
    void shouldAdvanceConsecutiveMovementsThroughClockTicks() {
        assertTrue(
                movementService.startRoute(List.of(A, B))
        );

        clock.tick(2.0);

        assertEquals(
                new Movement(A, B, 50.0, 20.0),
                taxi.getActiveMovement().orElseThrow()
        );
        assertEquals(A, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());

        clock.tick(3.0);

        assertStationaryAt(B);
        assertEquals(5.0, clock.getCurrentTime());

        clock.tick(2.0);

        assertStationaryAt(B);
        assertEquals(7.0, clock.getCurrentTime());

        assertTrue(
                movementService.startRoute(List.of(B, C))
        );
        clock.tick(3.0);

        assertStationaryAt(C);
        assertEquals(10.0, clock.getCurrentTime());
    }

    @Test
    void shouldRemainStationaryWithoutActiveMovement() {

        // Act
        clock.tick(5.0);

        // Assert
        assertEquals(A, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
    }

    @Test
    void shouldPreserveMovementAfterRejectedMovementRequest() {

        // Arrange
        assertTrue(
                movementService.startRoute(List.of(A, B))
        );

        clock.tick(1.0);

        // Act
        assertFalse(
                movementService.startRoute(List.of(A, B))
        );

        clock.tick(1.0);

        // Assert
        Movement movement = taxi.getActiveMovement()
                .orElseThrow();

        assertEquals(20.0, movement.distanceTravelled());
        assertEquals(B, movement.toNodeId());
        assertEquals(A, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());
    }

    @Test
    void shouldNotAdvanceTaxiAfterInvalidMovementRequest() {

        // Arrange
        assertFalse(
                movementService.startRoute(List.of(A, C))
        );

        // Act
        clock.tick(5.0);

        // Assert
        assertStationaryAt(A);

        // Verify that a subsequent valid route succeeds
        assertTrue(
                movementService.startRoute(List.of(A, B))
        );

        clock.tick(5.0);

        assertStationaryAt(B);
    }
    @Test
    void shouldMoveTaxiAutomaticallyWhenSchedulerIsRunning() {

        // Arrange
        assertTrue(
                movementService.startRoute(List.of(A, B))
        );

        try (SimulationScheduler scheduler =
                     new SimulationScheduler(clock, 50)) {

            // Act
            scheduler.start();

            // Assert
            await()
                    .atMost(Duration.ofSeconds(8))
                    .untilAsserted(() -> {
                        assertEquals(B, taxi.getCurrentNode());
                        assertFalse(taxi.isMoving());
                    });
        }
    }
    @Test
    void shouldNotifyPositionObserverAfterMovementUpdate() {

        // Arrange
        List<TaxiPositionSnapshot> observedPositions =
                new ArrayList<>();

        clock.addListener(elapsedSeconds ->
                observedPositions.add(taxi.getPositionSnapshot())
        );

        assertTrue(movementService.startRoute(List.of(A, B)));

        // Act
        clock.tick(2.0);
        clock.tick(3.0);

        // Assert
        assertEquals(2, observedPositions.size());

        TaxiPositionSnapshot firstSnapshot =
                observedPositions.getFirst();

        assertEquals(A, firstSnapshot.currentNodeId());

        assertEquals(
                20.0,
                firstSnapshot.activeMovement()
                        .orElseThrow()
                        .distanceTravelled(),
                0.000001
        );

        TaxiPositionSnapshot secondSnapshot =
                observedPositions.get(1);

        assertEquals(B, secondSnapshot.currentNodeId());
        assertTrue(secondSnapshot.activeMovement().isEmpty());
    }
    private void assertStationaryAt(long node) {
        assertEquals(node, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
    }
}
