package application;

import model.city.AStar;
import model.city.Node;
import model.city.RoadNetwork;
import model.service.RoadNetworkService;
import model.taxi.Movement;
import model.taxi.Taxi;
import model.taxi.TaxiSnapshot;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TaxiMovementServiceTest {

    private static final long A = 101L;
    private static final long B = 102L;
    private static final long C = 103L;

    private static final double TAXI_SPEED = 10.0;

    private RoadNetwork roadNetwork;
    private RoadNetworkService roadNetworkService;
    private Taxi taxi;
    private TaxiMovementService movementService;

    @BeforeEach
    void setUp() {

        roadNetwork = new RoadNetwork(
                Map.of(
                        A, new Node(A, 44.5110, 11.3470),
                        B, new Node(B, 44.5115, 11.3470),
                        C, new Node(C, 44.5120, 11.3470)
                )
        );

        roadNetwork.addEdge(A, B, 50.0);
        roadNetwork.addEdge(B, C, 30.0);

        roadNetworkService = new RoadNetworkService(
                roadNetwork,
                new AStar(roadNetwork)
        );

        taxi = new Taxi(A, TAXI_SPEED);

        movementService = new TaxiMovementService(
                roadNetworkService,
                taxi
        );
    }

    @Test
    void shouldInitializeMovementTowardsAdjacentNode() {

        // Act
        boolean result = movementService.startMovement(B);

        // Assert
        assertTrue(result);
        assertTrue(taxi.isMoving());
        assertEquals(A, taxi.getCurrentNode());

        assertEquals(
                new Movement(A, B, 50.0, 0.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "Non-adjacent destination, 101, 103",
            "Against one-way road, 102, 101",
            "Unknown starting node, 999, 102",
            "Unknown destination, 101, 999",
            "Current node without connecting edge, 101, 101"
    })
    void shouldRejectMovementWithoutValidConnectingEdge(
            String scenario,
            long initialNode,
            long destination
    ) {

        // Arrange
        Taxi stationaryTaxi = new Taxi(
                initialNode,
                TAXI_SPEED
        );

        TaxiMovementService service =
                new TaxiMovementService(
                        roadNetworkService,
                        stationaryTaxi
                );

        TaxiSnapshot originalSnapshot =
                stationaryTaxi.getSnapshot();

        // Act
        boolean result = service.startMovement(destination);

        // Assert
        assertFalse(result);

        assertEquals(
                originalSnapshot,
                stationaryTaxi.getSnapshot()
        );
    }

    @ParameterizedTest
    @ValueSource(longs = {B, C})
    void shouldPreserveActiveMovementWhenNewMovementIsRejected(
            long destination
    ) {

        // Arrange
        roadNetwork.addEdge(A, C, 80.0);

        assertTrue(movementService.startMovement(B));

        movementService.tick(1.0);

        assertEquals(
                new Movement(A, B, 50.0, 10.0),
                taxi.getActiveMovement().orElseThrow()
        );

        TaxiSnapshot originalSnapshot = taxi.getSnapshot();

        // Act
        boolean result =
                movementService.startMovement(destination);

        // Assert
        assertFalse(result);

        assertEquals(
                originalSnapshot,
                taxi.getSnapshot()
        );
    }

    @Test
    void shouldInitializeMovementUsingLowestConnectingEdgeDistance() {

        // Arrange
        roadNetwork.addEdge(A, B, 70.0);
        roadNetwork.addEdge(A, B, 40.0);

        // Act
        boolean result = movementService.startMovement(B);

        // Assert
        assertTrue(result);

        assertEquals(
                new Movement(A, B, 40.0, 0.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldAdvanceMovementWhenTickOccurs() {

        // Arrange
        assertTrue(movementService.startMovement(B));

        // Act
        movementService.tick(2.0);

        // Assert
        assertTrue(taxi.isMoving());
        assertEquals(A, taxi.getCurrentNode());

        assertEquals(
                new Movement(A, B, 50.0, 20.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldCompleteMovementWhenDestinationIsReached() {

        // Arrange
        assertTrue(movementService.startMovement(B));

        // Act
        movementService.tick(5.0);

        // Assert
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
        assertEquals(B, taxi.getCurrentNode());
    }

    @Test
    void shouldRejectNullTaxiWhenCreated() {

        // Act & Assert
        assertThrows(
                NullPointerException.class,
                () -> new TaxiMovementService(
                        roadNetworkService,
                        null
                )
        );
    }

    @Test
    void shouldRejectNullRoadNetworkServiceWhenCreated() {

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