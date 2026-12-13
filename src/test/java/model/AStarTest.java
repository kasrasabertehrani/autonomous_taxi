package model;



import model.city.AStar;
import model.city.DistanceCalculator;
import model.city.Node;
import model.city.RoadNetwork;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AStarTest {

    @Test
    void shouldFindShortestRouteByDistance() {

        // Arrange
        Node a = new Node(1L, 44.500, 11.300);
        Node b = new Node(2L, 44.500, 11.301);
        Node c = new Node(3L, 44.510, 11.301);
        Node d = new Node(4L, 44.500, 11.303);
        Node e = new Node(5L, 44.500, 11.302);

        RoadNetwork network = new RoadNetwork(
                Map.of(
                        a.id(), a,
                        b.id(), b,
                        c.id(), c,
                        d.id(), d,
                        e.id(), e
                )
        );

        // Longer route
        connect(network, a, c);
        connect(network, c, d);

        // Shorter route
        connect(network, a, b);
        connect(network, b, e);
        connect(network, e, d);

        AStar aStar = new AStar();

        // Act
        List<Long> path = aStar.findPath(
                network, a.id(), d.id()
        );

        // Assert
        assertEquals(
                List.of(a.id(), b.id(), e.id(), d.id()),
                path
        );
    }

    @Test
    void shouldReturnSingleNodeWhenStartEqualsGoal() {

        // Arrange
        Node a = new Node(1L, 44.500, 11.300);

        RoadNetwork network = new RoadNetwork(
                Map.of(a.id(), a)
        );

        AStar aStar = new AStar();

        // Act
        List<Long> path = aStar.findPath(
                network, a.id(), a.id()
        );

        // Assert
        assertEquals(List.of(a.id()), path);
    }
    @Test
    void shouldReturnEmptyPathWhenDestinationIsUnreachable() {

        // Arrange
        Node a = new Node(1L, 44.500, 11.300);
        Node b = new Node(2L, 44.500, 11.301);
        Node c = new Node(3L, 44.500, 11.302);

        RoadNetwork network = new RoadNetwork(
                Map.of(
                        a.id(), a,
                        b.id(), b,
                        c.id(), c
                )
        );

        connect(network, a, b);

        AStar aStar = new AStar();

        // Act
        List<Long> path = aStar.findPath(
                network, a.id(), c.id()
        );

        // Assert
        assertTrue(path.isEmpty());
    }
    @Test
    void shouldRespectDirectedRoadConnections() {

        // Arrange
        Node a = new Node(1L, 44.500, 11.300);
        Node b = new Node(2L, 44.500, 11.301);

        RoadNetwork network = new RoadNetwork(
                Map.of(a.id(), a, b.id(), b)
        );

        connect(network, a, b);

        AStar aStar = new AStar();

        // Act
        List<Long> forwardPath = aStar.findPath(
                network, a.id(), b.id()
        );

        List<Long> reversePath = aStar.findPath(
                network, b.id(), a.id()
        );

        // Assert
        assertEquals(List.of(a.id(), b.id()), forwardPath);
        assertTrue(reversePath.isEmpty());
    }
    @Test
    void shouldFindShortestPathInNetworkContainingCycle() {

        // Arrange
        Node a = new Node(1L, 44.500, 11.300);
        Node b = new Node(2L, 44.500, 11.301);
        Node c = new Node(3L, 44.501, 11.301);
        Node d = new Node(4L, 44.500, 11.302);

        RoadNetwork network = new RoadNetwork(
                Map.of(
                        a.id(), a,
                        b.id(), b,
                        c.id(), c,
                        d.id(), d
                )
        );

        connect(network, a, b);
        connect(network, b, c);
        connect(network, c, a);
        connect(network, b, d);

        AStar aStar = new AStar();

        // Act
        List<Long> path = aStar.findPath(
                network, a.id(), d.id()
        );

        // Assert
        assertEquals(
                List.of(a.id(), b.id(), d.id()),
                path
        );
    }
    @Test
    void shouldRejectUnknownStartNode() {

        // Arrange
        Node a = new Node(1L, 44.500, 11.300);

        RoadNetwork network = new RoadNetwork(
                Map.of(a.id(), a)
        );

        AStar aStar = new AStar();

        // Act & Assert
        assertThrows(
                IllegalArgumentException.class,
                () -> aStar.findPath(network, 999L, a.id())
        );
    }

    @Test
    void shouldRejectUnknownDestinationNode() {

        // Arrange
        Node a = new Node(1L, 44.500, 11.300);

        RoadNetwork network = new RoadNetwork(
                Map.of(a.id(), a)
        );

        AStar aStar = new AStar();

        // Act & Assert
        assertThrows(
                IllegalArgumentException.class,
                () -> aStar.findPath(network, a.id(), 999L)
        );
    }

    private void connect(
            RoadNetwork network,
            Node from,
            Node to
    ) {
        network.addEdge(
                from.id(),
                to.id(),
                DistanceCalculator.distance(from, to)
        );
    }
}
