package model;

import application.MapLoader;
import application.RoadNetworkBuilder;
import infrastructure.OsmMapDataSource;

import model.city.AStar;
import model.city.MapData;
import model.city.RoadNetwork;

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
        MapLoader mapLoader = new MapLoader(
                new OsmMapDataSource("/filtered_map.osm")
        );

        MapData mapData = mapLoader.load();

        RoadNetwork network =
                new RoadNetworkBuilder().build(mapData);

        AStar aStar = new AStar();

        assertTrue(network.findEdge(A, C).isEmpty());

        // Act
        List<Long> path = aStar.findPath(network, A, C);

        // Assert
        assertEquals(List.of(A, B, C), path);
    }
}
