package infra.view;

import model.network.Edge;
import model.network.Node;
import model.network.RoadNetwork;
import model.taxi.Taxi;
import model.taxi.TaxiPositionSnapshot;

import javax.swing.JPanel;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.util.Objects;

public class RoadNetworkPanel extends JPanel {

    private static final int PADDING = 30;
    private static final double TAXI_RADIUS = 7.0;

    private final RoadNetwork roadNetwork;
    private final Taxi taxi;
    private final TaxiPositionProjection taxiPositionProjection;

    public RoadNetworkPanel(
            RoadNetwork roadNetwork,
            Taxi taxi
    ) {

        this.roadNetwork = Objects.requireNonNull(roadNetwork);
        this.taxi = Objects.requireNonNull(taxi);
        this.taxiPositionProjection = new TaxiPositionProjection(roadNetwork);

        setPreferredSize(new Dimension(1000, 800));
        setBackground(Color.WHITE);
    }

    @Override
    protected void paintComponent(Graphics graphics) {

        super.paintComponent(graphics);

        if (getWidth() <= 0 || getHeight() <= 0) {
            return;
        }

        if (roadNetwork.getNodes().isEmpty()) {
            return;
        }

        Graphics2D g2 = (Graphics2D) graphics.create();

        try {

            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            MapProjection projection = new MapProjection(
                    roadNetwork.getNodes(),
                    getWidth(),
                    getHeight(),
                    PADDING
            );

            drawRoadNetwork(g2, projection);

            drawTaxi(g2, projection);

            drawAttribution(g2);

        } finally {
            g2.dispose();
        }
    }

    private void drawRoadNetwork(
            Graphics2D g2,
            MapProjection projection
    ) {

        g2.setColor(new Color(160, 160, 160));

        g2.setStroke(new BasicStroke(
                2.0f,
                BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND
        ));

        for (Node from : roadNetwork.getNodes()) {

            Point2D fromPoint = projection.project(from);

            for (Edge edge :
                    roadNetwork.getNeighbours(from.id())) {

                Node to = roadNetwork.getNode(
                        edge.destination()
                );

                Point2D toPoint = projection.project(to);

                g2.draw(new Line2D.Double(
                        fromPoint,
                        toPoint
                ));
            }
        }
    }
    private void drawTaxi(
            Graphics2D g2,
            MapProjection projection
    ) {

        TaxiPositionSnapshot snapshot =
                taxi.getPositionSnapshot();

        Point2D position = taxiPositionProjection.project(
                snapshot,
                projection
        );

        double x = position.getX();
        double y = position.getY();

        Ellipse2D marker = new Ellipse2D.Double(
                x - TAXI_RADIUS,
                y - TAXI_RADIUS,
                TAXI_RADIUS * 2,
                TAXI_RADIUS * 2
        );

        g2.setColor(new Color(255, 193, 7));
        g2.fill(marker);

        g2.setColor(Color.BLACK);
        g2.setStroke(new BasicStroke(1.5f));
        g2.draw(marker);
    }

    private void drawAttribution(Graphics2D g2) {

        g2.setColor(Color.DARK_GRAY);

        g2.drawString(
                "© OpenStreetMap contributors",
                10,
                getHeight() - 10
        );
    }
}
