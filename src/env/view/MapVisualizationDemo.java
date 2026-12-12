package view;

import application.MapLoader;
import application.RoadNetworkBuilder;
import application.SimulationClock;
import application.TaxiMovementService;
import infrastructure.OsmMapDataSource;
import infrastructure.SimulationScheduler;
import model.city.MapData;
import model.city.RoadNetwork;

import model.taxi.Taxi;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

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

        double taxiSpeed = 10.0;

        Taxi taxi = new Taxi(initialNodeId, taxiSpeed);

        TaxiMovementService movementService =
                new TaxiMovementService(roadNetwork, taxi);

        // Initialize simulation clock.
        SimulationClock clock = new SimulationClock();

        // Register physical movement listener first.
        clock.addListener(movementService);

        if (!movementService.startMovement(destinationNodeId)) {
            throw new IllegalStateException(
                    "Could not start demonstration movement"
            );
        }

        SwingUtilities.invokeLater(() -> {

            RoadNetworkPanel panel =
                    new RoadNetworkPanel(roadNetwork, taxi);

            // Register GUI listener after movement listener.
            clock.addListener(
                    elapsedSeconds -> panel.repaint()
            );

            SimulationScheduler scheduler =
                    new SimulationScheduler(clock, 50);

            JFrame frame = new JFrame(
                    "Autonomous Taxi Simulation"
            );

            frame.setDefaultCloseOperation(
                    JFrame.DISPOSE_ON_CLOSE
            );

            // Shut down the scheduler when the window closes.
            frame.addWindowListener(new WindowAdapter() {

                @Override
                public void windowClosed(WindowEvent e) {
                    scheduler.close();
                }
            });

            frame.setContentPane(panel);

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

            // Start the simulation after initialization.
            scheduler.start();
        });
    }
}
