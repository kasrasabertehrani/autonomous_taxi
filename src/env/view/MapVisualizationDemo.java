package view;

import application.MapLoader;
import application.RoadNetworkBuilder;
import application.TaxiMovementService;
import infrastructure.OsmMapDataSource;
import model.city.MapData;
import model.city.RoadNetwork;
import model.taxi.Movement;
import model.taxi.Taxi;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;


public class MapVisualizationDemo {

    public static void main(String[] args) throws Exception {

        var dataSource =
                new OsmMapDataSource("/filtered_map.osm");

        MapLoader mapLoader = new MapLoader(dataSource);

        MapData mapData = mapLoader.load();

        RoadNetworkBuilder builder =
                new RoadNetworkBuilder();

        RoadNetwork roadNetwork = builder.build(mapData);


        long initialNodeId = 9168219141L;
        long destinationNodeId = 2400707716L;

        Taxi taxi = new Taxi(initialNodeId, 10.0);

        TaxiMovementService movementService =
                new TaxiMovementService(roadNetwork, taxi);

        if (!movementService.startMovement(destinationNodeId)) {
            throw new IllegalStateException(
                    "Could not start demonstration movement"
            );
        }

        Movement movement = taxi.getActiveMovement()
                .orElseThrow();

        double travelTime = movement.totalDistance() / 10.0;

        // Advance the taxi through 40% of the road.
        movementService.tick(travelTime * 0.9);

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
