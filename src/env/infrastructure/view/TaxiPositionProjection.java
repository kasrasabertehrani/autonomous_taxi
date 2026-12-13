package infrastructure.view;

import model.city.Node;
import model.city.RoadNetwork;
import model.taxi.Movement;
import model.taxi.TaxiPositionSnapshot;

import java.awt.geom.Point2D;
import java.util.Objects;

public class TaxiPositionProjection {

    private final RoadNetwork roadNetwork;

    public TaxiPositionProjection(RoadNetwork roadNetwork) {
        this.roadNetwork = Objects.requireNonNull(roadNetwork);
    }

    public Point2D.Double project(
            TaxiPositionSnapshot snapshot,
            MapProjection mapProjection
    ) {

        if (snapshot.activeMovement().isPresent()) {

            Movement movement =
                    snapshot.activeMovement().orElseThrow();

            return projectMovement(movement, mapProjection);
        }

        Node currentNode =
                requireNode(snapshot.currentNodeId());

        return mapProjection.project(currentNode);
    }

    private Point2D.Double projectMovement(
            Movement movement,
            MapProjection mapProjection
    ) {

        Node from = requireNode(movement.fromNodeId());
        Node to = requireNode(movement.toNodeId());

        Point2D fromPoint = mapProjection.project(from);
        Point2D toPoint = mapProjection.project(to);

        double progress = movement.progress();

        double x = fromPoint.getX()
                + (toPoint.getX() - fromPoint.getX())
                * progress;

        double y = fromPoint.getY()
                + (toPoint.getY() - fromPoint.getY())
                * progress;

        return new Point2D.Double(x, y);
    }

    private Node requireNode(long nodeId) {

        Node node = roadNetwork.getNode(nodeId);

        if (node == null) {
            throw new IllegalStateException(
                    "Unknown taxi node: " + nodeId
            );
        }

        return node;
    }
}
