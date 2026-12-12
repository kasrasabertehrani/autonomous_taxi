package model.taxi;

public record Movement(
        long fromNodeId,
        long toNodeId,
        double totalDistance,
        double distanceTravelled
) {

    public Movement {
        if (!Double.isFinite(totalDistance)
                || totalDistance < 0) {
            throw new IllegalArgumentException(
                    "Invalid total distance"
            );
        }

        if (!Double.isFinite(distanceTravelled)
                || distanceTravelled < 0
                || distanceTravelled > totalDistance) {
            throw new IllegalArgumentException(
                    "Invalid distance travelled"
            );
        }
    }

    public Movement advance(double distance) {

        if (!Double.isFinite(distance) || distance < 0) {
            throw new IllegalArgumentException(
                    "Invalid advancement distance"
            );
        }

        double newDistance = Math.min(
                totalDistance,
                distanceTravelled + distance
        );

        return new Movement(
                fromNodeId,
                toNodeId,
                totalDistance,
                newDistance
        );
    }

    public boolean isCompleted() {
        return distanceTravelled >= totalDistance;
    }

    public double progress() {

        if (totalDistance == 0.0) {
            return 1.0;
        }

        return distanceTravelled / totalDistance;
    }
}
