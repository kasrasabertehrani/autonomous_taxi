package model;

import model.city.Node;
import model.city.RoadNetwork;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RoadNetworkTest {

    @Test
    void shouldExposeAllNodesForObservation() {

        // Arrange
        Node first = new Node(101L, 44.5110, 11.3470);
        Node second = new Node(102L, 44.5120, 11.3480);

        RoadNetwork network = new RoadNetwork(
                Map.of(
                        first.id(), first,
                        second.id(), second
                )
        );

        // Act
        Collection<Node> nodes = network.getNodes();

        // Assert
        assertEquals(2, nodes.size());

        assertEquals(
                Set.of(first, second),
                new HashSet<>(nodes)
        );
    }

    @Test
    void shouldPreventExternalModificationOfNodes() {

        // Arrange
        Node node = new Node(101L, 44.5110, 11.3470);

        RoadNetwork network = new RoadNetwork(
                Map.of(node.id(), node)
        );

        // Act & Assert
        assertThrows(
                UnsupportedOperationException.class,
                () -> network.getNodes().clear()
        );

        assertEquals(1, network.getNodeCount());
        assertEquals(node, network.getNode(101L));
    }

    @Test
    void shouldReturnEmptyCollectionForEmptyNetwork() {

        RoadNetwork network = new RoadNetwork(Map.of());

        assertTrue(network.getNodes().isEmpty());
    }
}
