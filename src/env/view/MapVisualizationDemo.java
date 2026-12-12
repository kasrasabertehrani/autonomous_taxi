package view;

import application.MapLoader;
import application.RoadNetworkBuilder;
import infrastructure.OsmMapDataSource;
import model.city.MapData;
import model.city.Node;
import model.city.RoadNetwork;
import model.taxi.Taxi;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.util.Comparator;

public class MapVisualizationDemo {

    public static void main(String[] args) throws Exception {

        var dataSource =
                new OsmMapDataSource("/filtered_map.osm");

        MapLoader mapLoader = new MapLoader(dataSource);

        MapData mapData = mapLoader.load();

        RoadNetworkBuilder builder =
                new RoadNetworkBuilder();

        RoadNetwork roadNetwork = builder.build(mapData);

        Node initialNode = roadNetwork.getNodes()
                .stream()
                .filter(node ->
                        !roadNetwork.getNeighbours(node.id()).isEmpty()
                )
                .min(Comparator.comparingLong(Node::id))
                .orElseThrow();

        Taxi taxi = new Taxi(initialNode.id(), 10.0);

        System.out.println(
                "Nodes: " + roadNetwork.getNodeCount()
        );

        System.out.println(
                "Edges: " + roadNetwork.getEdgeCount()
        );

        SwingUtilities.invokeLater(() -> {

            JFrame frame = new JFrame(
                    "Autonomous Taxi Simulation"
            );

            frame.setDefaultCloseOperation(
                    JFrame.EXIT_ON_CLOSE
            );

            frame.setContentPane(
                    new RoadNetworkPanel(roadNetwork, taxi)
            );

            frame.pack();

            Rectangle availableScreen =
                    GraphicsEnvironment
                            .getLocalGraphicsEnvironment()
                            .getMaximumWindowBounds();

            frame.setSize(
                    Math.min(
                            frame.getWidth(),
                            availableScreen.width
                    ),
                    Math.min(
                            frame.getHeight(),
                            availableScreen.height
                    )
            );

            frame.setLocationRelativeTo(null);

            frame.setVisible(true);
        });
    }
}
