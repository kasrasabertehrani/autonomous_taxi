package infrastructure.view;


import model.city.RoadNetwork;
import model.taxi.Taxi;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public final class SimulationWindow implements AutoCloseable {

    private final JFrame frame;
    private final RoadNetworkPanel panel;

    public SimulationWindow(
            RoadNetwork roadNetwork,
            Taxi taxi,
            Runnable onUserClose
    ) {

        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException(
                    "Window must be created on the EDT"
            );
        }

        panel = new RoadNetworkPanel(roadNetwork, taxi);

        frame = new JFrame(
                "Autonomous Taxi Simulation"
        );

        frame.setDefaultCloseOperation(
                JFrame.DISPOSE_ON_CLOSE
        );

        frame.addWindowListener(new WindowAdapter() {

            @Override
            public void windowClosing(WindowEvent e) {
                onUserClose.run();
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
    }

    public void show() {
        frame.setVisible(true);
    }

    public void requestRepaint() {
        panel.repaint();
    }

    @Override
    public void close() {

        if (SwingUtilities.isEventDispatchThread()) {
            frame.dispose();
        } else {
            SwingUtilities.invokeLater(frame::dispose);
        }
    }
}
