package model.trip;

import model.network.AStar;
import model.network.Node;
import model.network.RoadNetwork;
import model.trip.planning.AStarRouteEstimator;
import model.trip.planning.RouteEstimate;
import model.trip.planning.RouteEstimator;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AStarRouteEstimatorTest {

    @Test
    void sumsEdgeCostsAndConvertsToTime() {
        RoadNetwork network = new RoadNetwork(Map.of(
                1L, new Node(1L, 44.500, 11.300),
                2L, new Node(2L, 44.500, 11.301),
                3L, new Node(3L, 44.500, 11.302)));
        network.addEdge(1, 2, 100);
        network.addEdge(2, 3, 200);
        RouteEstimator estimator = new AStarRouteEstimator(network, new AStar(network), 10.0);

        RouteEstimate route = estimator.estimate(1, 3);

        assertEquals(List.of(1L, 2L, 3L), route.path());
        assertEquals(300.0, route.distanceMeters());
        assertEquals(30.0, route.durationSeconds(), 1e-9);
        assertFalse(estimator.estimate(3, 1).isReachable());
    }

    @Test
    void rejectsInvalidSpeed() {
        RoadNetwork network = new RoadNetwork(Map.of());
        AStar aStar = new AStar(network);

        for (double speed : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class,
                    () -> new AStarRouteEstimator(network, aStar, speed));
        }
    }
}
