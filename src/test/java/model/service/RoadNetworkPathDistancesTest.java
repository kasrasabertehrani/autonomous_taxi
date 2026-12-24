package model.service;

import model.network.AStar;
import model.network.Node;
import model.network.RoadNetwork;
import model.network.RoadNetworkService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RoadNetworkPathDistancesTest {

    private static final long A = 101L;
    private static final long B = 102L;
    private static final long C = 103L;
    private static final long D = 104L;

    private RoadNetwork roadNetwork;
    private RoadNetworkService roadNetworkService;

    @BeforeEach
    void setUp() {

        roadNetwork = new RoadNetwork(Map.of(
                A, new Node(A, 44.5110, 11.3470),
                B, new Node(B, 44.5115, 11.3470),
                C, new Node(C, 44.5120, 11.3470),
                D, new Node(D, 44.5125, 11.3470)
        ));

        roadNetwork.addEdge(A, B, 3.0);
        roadNetwork.addEdge(B, C, 2.0);
        roadNetwork.addEdge(C, D, 7.0);

        roadNetworkService = new RoadNetworkService(
                roadNetwork,
                new AStar(roadNetwork)
        );
    }

    @Test
    void shouldReturnDistancesInPathOrder() {

        List<Double> distances = roadNetworkService
                .findPathDistances(List.of(A, B, C, D))
                .orElseThrow();

        assertEquals(
                List.of(3.0, 2.0, 7.0),
                distances
        );
    }

    @Test
    void shouldReturnDistanceForSingleEdge() {

        assertEquals(
                List.of(3.0),
                roadNetworkService
                        .findPathDistances(List.of(A, B))
                        .orElseThrow()
        );
    }

    @Test
    void shouldRejectNonAdjacentNodes() {

        assertTrue(
                roadNetworkService
                        .findPathDistances(List.of(A, C))
                        .isEmpty()
        );
    }

    @Test
    void shouldRejectInvalidIntermediateConnection() {

        assertTrue(
                roadNetworkService
                        .findPathDistances(List.of(A, B, D))
                        .isEmpty()
        );
    }

    @Test
    void shouldRejectPathAgainstOneWayRoad() {

        assertTrue(
                roadNetworkService
                        .findPathDistances(List.of(B, A))
                        .isEmpty()
        );
    }

    @Test
    void shouldRejectUnknownNode() {

        assertTrue(
                roadNetworkService
                        .findPathDistances(List.of(A, 999L))
                        .isEmpty()
        );
    }

    @Test
    void shouldRejectNullPath() {

        assertTrue(
                roadNetworkService
                        .findPathDistances(null)
                        .isEmpty()
        );
    }

    @Test
    void shouldRejectEmptyPath() {

        assertTrue(
                roadNetworkService
                        .findPathDistances(List.of())
                        .isEmpty()
        );
    }

    @Test
    void shouldRejectPathContainingOnlyOneNode() {

        assertTrue(
                roadNetworkService
                        .findPathDistances(List.of(A))
                        .isEmpty()
        );
    }

    @Test
    void shouldRejectPathContainingNullNode() {

        assertTrue(
                roadNetworkService
                        .findPathDistances(
                                Arrays.asList(A, null, C)
                        )
                        .isEmpty()
        );
    }

    @Test
    void shouldUseShortestDirectEdgeWhenParallelEdgesExist() {

        roadNetwork.addEdge(A, B, 1.0);

        assertEquals(
                List.of(1.0),
                roadNetworkService
                        .findPathDistances(List.of(A, B))
                        .orElseThrow()
        );
    }

    @Test
    void shouldReturnUnmodifiableDistances() {

        List<Double> distances = roadNetworkService
                .findPathDistances(List.of(A, B, C))
                .orElseThrow();

        assertThrows(
                UnsupportedOperationException.class,
                distances::clear
        );
    }
}
