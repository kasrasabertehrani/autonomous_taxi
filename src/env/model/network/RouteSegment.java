package model.network;

public record RouteSegment(
        long fromNodeId,
        long toNodeId,
        double distance
) {

    public RouteSegment {

        if (!Double.isFinite(distance) || distance < 0) {

            throw new IllegalArgumentException(
                    "Invalid segment distance"
            );
        }
    }
}
