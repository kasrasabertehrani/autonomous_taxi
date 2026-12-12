package model;
import application.SimulationClock;
import application.TaxiMovementService;
import infrastructure.SimulationScheduler;
import model.city.Node;
import model.city.RoadNetwork;
import model.taxi.Movement;
import model.taxi.Taxi;
import model.taxi.TaxiPositionSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

class SimulationMovementTest {

    private static final long A = 101L;
    private static final long B = 102L;
    private static final long C = 103L;

    private SimulationClock clock;
    private TaxiMovementService movementService;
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

        movementService = new TaxiMovementService(
                roadNetwork,
                taxi
        );

        clock = new SimulationClock();

        clock.addListener(movementService);
    }

    @Test
    void shouldAdvanceTaxiMovementWhenClockTicks() {

        // Arrange
        assertTrue(movementService.startMovement(B));

        // Act
        clock.tick(2.0);

        // Assert
        Movement movement = taxi.getActiveMovement()
                .orElseThrow();

        assertEquals(20.0, movement.distanceTravelled());
        assertEquals(A, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());
    }

    @Test
    void shouldReachDestinationThroughSimulationTicks() {

        // Arrange
        assertTrue(movementService.startMovement(B));

        // Act
        clock.tick(2.0);
        clock.tick(3.0);

        // Assert
        assertEquals(B, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
        assertEquals(5.0, clock.getCurrentTime());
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
    void shouldRemainAtDestinationAfterAdditionalTicks() {

        // Arrange
        assertTrue(movementService.startMovement(B));
        clock.tick(5.0);

        // Act
        clock.tick(2.0);

        // Assert
        assertEquals(B, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
        assertEquals(7.0, clock.getCurrentTime());
    }

    @Test
    void shouldAdvanceNewMovementAfterPreviousMovementCompletes() {

        // Arrange
        assertTrue(movementService.startMovement(B));
        clock.tick(5.0);

        // Act
        assertTrue(movementService.startMovement(C));
        clock.tick(3.0);

        // Assert
        assertEquals(C, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
        assertEquals(8.0, clock.getCurrentTime());
    }

    @Test
    void shouldPreserveMovementAfterRejectedMovementRequest() {

        // Arrange
        assertTrue(movementService.startMovement(B));
        clock.tick(1.0);

        // Act
        assertFalse(movementService.startMovement(B));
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
        assertFalse(movementService.startMovement(C));

        // Act
        clock.tick(5.0);

        // Assert
        assertEquals(A, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());

        // Verify that a subsequent valid movement succeeds.
        assertTrue(movementService.startMovement(B));

        clock.tick(5.0);

        assertEquals(B, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
    }
    @Test
    void shouldMoveTaxiAutomaticallyWhenSchedulerIsRunning() {

        // Arrange
        assertTrue(movementService.startMovement(B));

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
        Node first = new Node(101L, 44.51, 11.34);
        Node second = new Node(102L, 44.52, 11.35);

        RoadNetwork roadNetwork = new RoadNetwork(
                Map.of(first.id(), first, second.id(), second)
        );

        roadNetwork.addEdge(101L, 102L, 50.0);

        Taxi taxi = new Taxi(101L, 10.0);

        TaxiMovementService movementService =
                new TaxiMovementService(roadNetwork, taxi);

        SimulationClock clock = new SimulationClock();

        List<TaxiPositionSnapshot> observedPositions =
                new ArrayList<>();

        clock.addListener(movementService);

        clock.addListener(elapsedSeconds ->
                observedPositions.add(taxi.getPositionSnapshot())
        );

        assertTrue(movementService.startMovement(102L));

        // Act
        clock.tick(2.0);
        clock.tick(3.0);

        // Assert
        assertEquals(2, observedPositions.size());

        TaxiPositionSnapshot firstSnapshot =
                observedPositions.getFirst();

        assertEquals(101L, firstSnapshot.currentNodeId());

        assertEquals(
                20.0,
                firstSnapshot.activeMovement()
                        .orElseThrow()
                        .distanceTravelled(),
                0.000001
        );

        TaxiPositionSnapshot secondSnapshot =
                observedPositions.get(1);

        assertEquals(102L, secondSnapshot.currentNodeId());
        assertTrue(secondSnapshot.activeMovement().isEmpty());
    }
}
