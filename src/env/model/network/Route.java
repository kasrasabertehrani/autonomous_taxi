package model.network;

import java.util.List;

public record Route(List<RouteSegment> segments) {

    public Route {

        segments = List.copyOf(segments);

        if (segments.isEmpty()) {

            throw new IllegalArgumentException(
                    "Route must contain at least one segment"
            );
        }

        for (int i = 1; i < segments.size(); i++) {

            if (segments.get(i - 1).toNodeId()
                    != segments.get(i).fromNodeId()) {

                throw new IllegalArgumentException(
                        "Route segments must be connected"
                );
            }
        }
    }

    public long startNodeId() {

        return segments.getFirst().fromNodeId();
    }

    public long destinationNodeId() {

        return segments.getLast().toNodeId();
    }

    public double totalDistance() {

        return segments.stream()
                .mapToDouble(RouteSegment::distance)
                .sum();
    }
}