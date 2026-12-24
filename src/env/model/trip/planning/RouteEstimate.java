package model.trip.planning;

import java.util.List;

// Route between nodes, with length and duration
public record RouteEstimate(List<Long> path, double distanceMeters, double durationSeconds) {
    public RouteEstimate {
        path = List.copyOf(path);
    }

    public boolean isReachable() {
        return !path.isEmpty();
    }
}
