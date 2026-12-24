package application.network;

import model.network.DistanceCalculator;
import model.network.MapData;
import model.network.Node;
import model.network.RoadDirection;
import model.network.RoadNetwork;
import model.network.Way;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RoadNetworkBuilderTest {

    private static final long A = 1L;
    private static final long B = 2L;
    private static final long C = 3L;
    private static final long D = 4L;

    private static final long WAY_ID = 10L;

    private static final double DELTA = 0.000001;

    private Map<Long, Node> nodes;

    @BeforeEach
    void setUp() {

        nodes = Map.of(
                A, new Node(A, 44.500, 11.300),
                B, new Node(B, 44.501, 11.300),
                C, new Node(C, 44.502, 11.300),
                D, new Node(D, 44.503, 11.300)
        );
    }

    @ParameterizedTest
    @CsvSource({
            "FORWARD, true, false, 2",
            "BACKWARD, false, true, 2",
            "BIDIRECTIONAL, true, true, 4"
    })
    void shouldConstructEdgesAccordingToRoadDirection(
            RoadDirection direction,
            boolean forward,
            boolean backward,
            int expectedEdgeCount
    ) throws IOException {

        // Arrange
        MapData mapData = new MapData(
                nodes,
                List.of(new Way(
                        WAY_ID,
                        List.of(A, B, C),
                        direction
                ))
        );

        RoadNetworkBuilder builder =
                new RoadNetworkBuilder(() -> mapData);

        // Act
        RoadNetwork network = builder.build();

        // Assert
        assertEquals(4, network.getNodeCount());

        assertEquals(
                expectedEdgeCount,
                network.getEdgeCount()
        );

        assertEquals(
                forward,
                network.findEdge(A, B).isPresent()
        );

        assertEquals(
                forward,
                network.findEdge(B, C).isPresent()
        );

        assertEquals(
                backward,
                network.findEdge(B, A).isPresent()
        );

        assertEquals(
                backward,
                network.findEdge(C, B).isPresent()
        );

        // Only consecutive nodes should be connected
        assertTrue(network.findEdge(A, C).isEmpty());
        assertTrue(network.findEdge(C, A).isEmpty());
    }

    @Test
    void shouldCalculateGeographicalDistanceForEachEdge()
            throws IOException {

        // Arrange
        MapData mapData = new MapData(
                nodes,
                List.of(new Way(
                        WAY_ID,
                        List.of(A, B, C),
                        RoadDirection.BIDIRECTIONAL
                ))
        );

        RoadNetworkBuilder builder =
                new RoadNetworkBuilder(() -> mapData);

        double expectedAB = DistanceCalculator.distance(
                nodes.get(A),
                nodes.get(B)
        );

        double expectedBC = DistanceCalculator.distance(
                nodes.get(B),
                nodes.get(C)
        );

        // Act
        RoadNetwork network = builder.build();

        // Assert
        assertEdgeCost(network, A, B, expectedAB);
        assertEdgeCost(network, B, A, expectedAB);

        assertEdgeCost(network, B, C, expectedBC);
        assertEdgeCost(network, C, B, expectedBC);
    }

    @Test
    void shouldPreserveIsolatedNodes() throws IOException {

        // Arrange
        MapData mapData = new MapData(
                nodes,
                List.of(new Way(
                        WAY_ID,
                        List.of(A, B, C),
                        RoadDirection.FORWARD
                ))
        );

        RoadNetworkBuilder builder =
                new RoadNetworkBuilder(() -> mapData);

        // Act
        RoadNetwork network = builder.build();

        // Assert
        assertEquals(nodes.get(D), network.getNode(D));

        assertTrue(network.getNeighbours(D).isEmpty());

        assertEquals(4, network.getNodeCount());
    }

    @Test
    void shouldRejectWayContainingUnknownNode() {

        // Arrange
        MapData mapData = new MapData(
                nodes,
                List.of(new Way(
                        WAY_ID,
                        List.of(A, 999L),
                        RoadDirection.FORWARD
                ))
        );

        RoadNetworkBuilder builder =
                new RoadNetworkBuilder(() -> mapData);

        // Act & Assert
        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                builder::build
        );

        assertEquals(
                "Missing node in way: " + WAY_ID,
                exception.getMessage()
        );
    }

    @Test
    void shouldPropagateDataSourceFailure() {

        // Arrange
        IOException expectedException =
                new IOException("Unable to load map");

        MapDataSourceProvider dataSource = () -> {
            throw expectedException;
        };

        RoadNetworkBuilder builder =
                new RoadNetworkBuilder(dataSource);

        // Act & Assert
        IOException actualException = assertThrows(
                IOException.class,
                builder::build
        );

        assertSame(expectedException, actualException);
    }

    @Test
    void shouldConstructEmptyNetworkFromEmptyMap()
            throws IOException {

        // Arrange
        MapData mapData = new MapData(
                Map.of(),
                List.of()
        );

        RoadNetworkBuilder builder =
                new RoadNetworkBuilder(() -> mapData);

        // Act
        RoadNetwork network = builder.build();

        // Assert
        assertEquals(0, network.getNodeCount());
        assertEquals(0, network.getEdgeCount());
    }

    @Test
    void shouldRejectNullDataSourceWhenCreated() {

        // Act & Assert
        assertThrows(
                NullPointerException.class,
                () -> new RoadNetworkBuilder(null)
        );
    }

    private void assertEdgeCost(
            RoadNetwork network,
            long from,
            long to,
            double expectedCost
    ) {

        double actualCost = network.findEdge(from, to)
                .orElseThrow()
                .cost();

        assertEquals(
                expectedCost,
                actualCost,
                DELTA
        );
    }
}