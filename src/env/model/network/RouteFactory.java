package model.network;

import java.util.ArrayList;
import java.util.List;

public final class RouteFactory {

    private RouteFactory() {
    }

    public static Route create(
            List<Long> nodeIds,
            List<Double> distances
    ) {

        List<Long> path = List.copyOf(nodeIds);

        List<Double> segmentDistances =
                List.copyOf(distances);

        if (path.size() < 2
                || segmentDistances.size()
                != path.size() - 1) {

            throw new IllegalArgumentException(
                    "Expected one distance per consecutive pair of nodes"
            );
        }

        List<RouteSegment> segments = new ArrayList<>();

        for (int i = 0; i < segmentDistances.size(); i++) {

            segments.add(
                    new RouteSegment(
                            path.get(i),
                            path.get(i + 1),
                            segmentDistances.get(i)
                    )
            );
        }

        return new Route(segments);
    }
}
