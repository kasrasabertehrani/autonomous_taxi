package view;

import bootstrap.SimulationBootstrap;
import bootstrap.SimulationRuntime;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class MapVisualizationDemo {

    public static void main(String[] args) throws Exception {

        long initialNodeId = 9168219141L;
        long destinationNodeId = 2400707716L;

        SimulationRuntime runtime =
                new SimulationBootstrap().initialize(
                        "/filtered_map.osm",
                        initialNodeId,
                        10.0,
                        50
                );

        if (!runtime.movementService()
                .startMovement(destinationNodeId)) {

            runtime.close();

            throw new IllegalStateException(
                    "Could not start demonstration movement"
            );
        }

        SwingUtilities.invokeLater(() -> {

            try {

                RoadNetworkPanel panel =
                        new RoadNetworkPanel(
                                runtime.roadNetwork(),
                                runtime.taxi()
                        );

                runtime.clock().addListener(
                        elapsedSeconds -> panel.repaint()
                );

                JFrame frame = new JFrame(
                        "Autonomous Taxi Simulation"
                );

                frame.setDefaultCloseOperation(
                        JFrame.DISPOSE_ON_CLOSE
                );

                frame.addWindowListener(
                        new WindowAdapter() {

                            @Override
                            public void windowClosed(
                                    WindowEvent e
                            ) {
                                runtime.close();
                            }
                        }
                );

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

                runtime.start();

            } catch (RuntimeException e) {

                runtime.close();

                throw e;
            }
        });
    }
}