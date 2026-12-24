package integration.simulation;

import application.network.RoadNetworkBuilder;
import infra.utils.OsmMapDataSource;

import model.network.AStar;
import model.network.RoadNetwork;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AStarIntegrationTest {

    private static final long A = 9168219141L;
    private static final long B = 2400707716L;
    private static final long C = 1455212850L;

    @Test
    void shouldFindPathBetweenNonAdjacentNodesOnRealMap()
            throws Exception {

        // Arrange
        RoadNetworkBuilder builder =
                new RoadNetworkBuilder(
                        new OsmMapDataSource(
                                "/filtered_map.osm"
                        )
                );

        RoadNetwork network = builder.build();

        AStar aStar = new AStar(network);

        assertTrue(network.findEdge(A, C).isEmpty());

        // Act
        List<Long> path = aStar.findPath(A, C);

        // Assert
        assertEquals(List.of(A, B, C), path);
    }
}