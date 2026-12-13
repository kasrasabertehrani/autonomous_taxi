package infrastructure.view;

import model.city.Node;

import java.awt.geom.Point2D;
import java.util.Collection;

public class MapProjection {

    private final double minLon;
    private final double maxLat;

    private final double longitudeCorrection;

    private final double scale;

    private final double offsetX;
    private final double offsetY;

    public MapProjection(
            Collection<Node> nodes,
            int viewportWidth,
            int viewportHeight,
            int padding
    ) {

        if (nodes.isEmpty()) {
            throw new IllegalArgumentException(
                    "Cannot project an empty map"
            );
        }

        if (viewportWidth <= 0 || viewportHeight <= 0) {
            throw new IllegalArgumentException(
                    "Viewport dimensions must be positive"
            );
        }

        if (padding < 0) {
            throw new IllegalArgumentException(
                    "Padding cannot be negative"
            );
        }

        // 1. Determine the geographical boundaries

        double minLat = nodes.stream()
                .mapToDouble(Node::latitude)
                .min()
                .orElseThrow();

        maxLat = nodes.stream()
                .mapToDouble(Node::latitude)
                .max()
                .orElseThrow();

        minLon = nodes.stream()
                .mapToDouble(Node::longitude)
                .min()
                .orElseThrow();

        double maxLon = nodes.stream()
                .mapToDouble(Node::longitude)
                .max()
                .orElseThrow();

        // 2. Correct longitude according to latitude

        double centerLatitude = (minLat + maxLat) / 2.0;

        longitudeCorrection = Math.cos(
                Math.toRadians(centerLatitude)
        );

        double mapWidth =
                (maxLon - minLon) * longitudeCorrection;

        double mapHeight = maxLat - minLat;

        // 3. Determine available drawing space

        double effectivePadding = Math.min(
                padding,
                (Math.min(viewportWidth, viewportHeight) - 1) / 2.0
        );

        double availableWidth =
                viewportWidth - 2 * effectivePadding;

        double availableHeight =
                viewportHeight - 2 * effectivePadding;

        // 4. Calculate uniform scaling factor

        if (mapWidth == 0.0 && mapHeight == 0.0) {

            scale = 1.0;

        } else {

            double scaleX = mapWidth == 0.0
                    ? Double.POSITIVE_INFINITY
                    : availableWidth / mapWidth;

            double scaleY = mapHeight == 0.0
                    ? Double.POSITIVE_INFINITY
                    : availableHeight / mapHeight;

            scale = Math.min(scaleX, scaleY);
        }

        // 5. Center the projected map

        double projectedWidth = mapWidth * scale;
        double projectedHeight = mapHeight * scale;

        offsetX = (viewportWidth - projectedWidth) / 2.0;
        offsetY = (viewportHeight - projectedHeight) / 2.0;
    }

    public Point2D.Double project(Node node) {

        double x = offsetX
                + (node.longitude() - minLon)
                * longitudeCorrection
                * scale;

        double y = offsetY
                + (maxLat - node.latitude())
                * scale;

        return new Point2D.Double(x, y);
    }
}
