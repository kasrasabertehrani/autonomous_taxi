
package application;

import model.city.Node;
import model.city.RoadNetwork;
import model.taxi.Movement;
import model.taxi.Taxi;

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

        taxi = new Taxi(A, TAXI_SPEED);

        movementService = new TaxiMovementService(
                roadNetwork,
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
                        roadNetwork,
                        stationaryTaxi
                );

        // Act
        boolean result = service.startMovement(destination);

        // Assert
        assertFalse(result);
        assertFalse(stationaryTaxi.isMoving());
        assertTrue(
                stationaryTaxi.getActiveMovement().isEmpty()
        );

        assertEquals(
                initialNode,
                stationaryTaxi.getCurrentNode()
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

        Movement original = taxi.getActiveMovement()
                .orElseThrow();

        assertEquals(
                new Movement(A, B, 50.0, 10.0),
                original
        );

        // Act
        boolean result =
                movementService.startMovement(destination);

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
