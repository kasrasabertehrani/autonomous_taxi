package model.network;

public class DistanceCalculator {

    private static final double EARTH_RADIUS = 6_371_000;

    public static double distance(Node from, Node to) {

        double lat1 = Math.toRadians(from.latitude());
        double lat2 = Math.toRadians(to.latitude());

        double deltaLat = lat2 - lat1;

        double deltaLon = Math.toRadians(
                to.longitude() - from.longitude()
        );

        double a =
                Math.pow(Math.sin(deltaLat / 2), 2)
                        + Math.cos(lat1)
                        * Math.cos(lat2)
                        * Math.pow(Math.sin(deltaLon / 2), 2);

        a = Math.clamp(a, 0.0, 1.0);

        double c = 2 * Math.asin(Math.sqrt(a));

        return EARTH_RADIUS * c;
    }
}
