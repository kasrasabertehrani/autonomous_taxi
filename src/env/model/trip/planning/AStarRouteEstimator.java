package model.trip.planning;

import model.network.AStar;
import model.network.RoadNetwork;

import java.util.List;
import java.util.Objects;

// Temporarily implemented logic as a placeholder for the feature needs to be added in the future
public final class AStarRouteEstimator implements RouteEstimator {

    private final RoadNetwork roadNetwork;
    private final AStar aStar;
    private final double speedMetersPerSecond;

    public AStarRouteEstimator(RoadNetwork roadNetwork, AStar aStar, double speedMetersPerSecond) {
        if (!Double.isFinite(speedMetersPerSecond) || speedMetersPerSecond <= 0) {
            throw new IllegalArgumentException("Invalid value for speed: it must be finite and positive");
        }
        this.roadNetwork = Objects.requireNonNull(roadNetwork);
        this.aStar = Objects.requireNonNull(aStar);
        this.speedMetersPerSecond = speedMetersPerSecond;
    }

    @Override
    public RouteEstimate estimate(long fromNodeId, long toNodeId) {
        if (fromNodeId == toNodeId) {
            return new RouteEstimate(List.of(fromNodeId), 0, 0);
        }
        List<Long> path = aStar.findPath(fromNodeId, toNodeId);
        if (path.isEmpty()) {
            return new RouteEstimate(List.of(), Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY);
        }
        double distance = 0;
        for (int i = 0; i + 1 < path.size(); i++) {
            long from = path.get(i);
            long to = path.get(i + 1);
            distance += roadNetwork.findEdge(from, to)
                    .orElseThrow(() -> new IllegalStateException("No edge " + from + " -> " + to))
                    .cost();
        }
        return new RouteEstimate(path, distance, distance / speedMetersPerSecond);
    }
}
