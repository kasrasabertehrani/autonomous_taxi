package model.service;

import model.city.AStar;
import model.city.Node;
import model.city.RoadNetwork;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class RoadNetworkDirectDistanceTest {

    private static final long A = 101L;
    private static final long B = 102L;
    private static final long C = 103L;

    private RoadNetwork roadNetwork;
    private RoadNetworkService roadNetworkService;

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
    }

    @ParameterizedTest
    @CsvSource({
            "101, 102, 50.0",
            "102, 103, 30.0"
    })
    void shouldReturnDistanceBetweenAdjacentNodes(
            long from,
            long to,
            double expectedDistance
    ) {

        // Act
        Optional<Double> result =
                roadNetworkService.findDirectDistance(from, to);

        // Assert
        assertEquals(
                Optional.of(expectedDistance),
                result
        );
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "Non-adjacent nodes, 101, 103",
            "Against one-way road, 102, 101",
            "Unknown starting node, 999, 102",
            "Unknown destination node, 101, 999",
            "Same node without connecting edge, 101, 101"
    })
    void shouldReturnEmptyWhenNoConnectingEdgeExists(
            String scenario,
            long from,
            long to
    ) {

        // Act
        Optional<Double> result =
                roadNetworkService.findDirectDistance(from, to);

        // Assert
        assertTrue(result.isEmpty());
    }

    @Test
    void shouldReturnLowestCostConnectingEdgeDistance() {

        // Arrange
        roadNetwork.addEdge(A, B, 70.0);
        roadNetwork.addEdge(A, B, 40.0);

        // Act
        Optional<Double> result =
                roadNetworkService.findDirectDistance(A, B);

        // Assert
        assertEquals(Optional.of(40.0), result);
    }
}