package application;

import model.city.Node;
import model.city.RoadNetwork;
import model.taxi.Movement;
import model.taxi.Taxi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TaxiMovementServiceTest {

    private static final long A = 101L;
    private static final long B = 102L;
    private static final long C = 103L;

    private RoadNetwork roadNetwork;
    private Taxi taxi;
    private TaxiMovementService movementService;

    @BeforeEach
    void setUp() {

        Map<Long, Node> nodes = Map.of(
                A, new Node(A, 44.5110, 11.3470),
                B, new Node(B, 44.5115, 11.3470),
                C, new Node(C, 44.5120, 11.3470)
        );

        roadNetwork = new RoadNetwork(nodes);

        roadNetwork.addEdge(A, B, 50.0);
        roadNetwork.addEdge(B, C, 30.0);

        taxi = new Taxi(A, 10.0);

        movementService = new TaxiMovementService(
                roadNetwork,
                taxi
        );
    }

    @Test
    void shouldStartMovementTowardsAdjacentNode() {

        // Act
        boolean result = movementService.startMovement(B);

        // Assert
        assertTrue(result);
        assertTrue(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isPresent());
    }

    @Test
    void shouldInitializeMovementWithCorrectProperties() {

        // Act
        assertTrue(movementService.startMovement(B));

        Movement movement = taxi.getActiveMovement()
                .orElseThrow();

        // Assert
        assertEquals(A, movement.fromNodeId());
        assertEquals(B, movement.toNodeId());
        assertEquals(50.0, movement.totalDistance());
        assertEquals(0.0, movement.distanceTravelled());
    }

    @Test
    void shouldRemainAtLastReachedNodeWhenMovementStarts() {

        // Act
        assertTrue(movementService.startMovement(B));

        // Assert
        assertEquals(A, taxi.getCurrentNode());
    }

    @Test
    void shouldRejectMovementToNonAdjacentNode() {

        // Act
        boolean result = movementService.startMovement(C);

        // Assert
        assertFalse(result);
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
        assertEquals(A, taxi.getCurrentNode());
    }

    @Test
    void shouldRejectMovementAgainstOneWayRoad() {

        // Arrange
        Taxi secondTaxi = new Taxi(B, 10.0);

        TaxiMovementService service =
                new TaxiMovementService(
                        roadNetwork,
                        secondTaxi
                );

        // Act
        boolean result = service.startMovement(A);

        // Assert
        assertFalse(result);
        assertFalse(secondTaxi.isMoving());
        assertTrue(secondTaxi.getActiveMovement().isEmpty());
        assertEquals(B, secondTaxi.getCurrentNode());
    }

    @Test
    void shouldRejectMovementToNonexistentNode() {

        // Act
        boolean result = movementService.startMovement(999L);

        // Assert
        assertFalse(result);
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
        assertEquals(A, taxi.getCurrentNode());
    }

    @Test
    void shouldRejectMovementToCurrentNodeWithoutConnectingEdge() {

        // Act
        boolean result = movementService.startMovement(A);

        // Assert
        assertFalse(result);
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
        assertEquals(A, taxi.getCurrentNode());
    }

    @Test
    void shouldRejectNewMovementWhileAlreadyMoving() {

        // Arrange
        assertTrue(movementService.startMovement(B));

        Movement original = taxi.getActiveMovement()
                .orElseThrow();

        // Act
        boolean result = movementService.startMovement(B);

        // Assert
        assertFalse(result);
        assertTrue(taxi.isMoving());
        assertEquals(A, taxi.getCurrentNode());

        assertEquals(
                original,
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldRejectNullTaxiWhenCreated() {

        // Act & Assert
        assertThrows(
                NullPointerException.class,
                () -> new TaxiMovementService(
                        roadNetwork,
                        null
                )
        );
    }

    @Test
    void shouldRejectNullRoadNetworkWhenCreated() {

        // Act & Assert
        assertThrows(
                NullPointerException.class,
                () -> new TaxiMovementService(
                        null,
                        taxi
                )
        );
    }
}