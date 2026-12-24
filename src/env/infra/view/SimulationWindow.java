package infra.view;

import model.network.RoadNetwork;
import model.taxi.Taxi;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

public final class SimulationWindow implements AutoCloseable {

    private final JFrame frame;
    private final RoadNetworkPanel panel;

    private SimulationWindow(
            RoadNetwork roadNetwork,
            Taxi taxi,
            Runnable onUserClose
    ) {

        panel = new RoadNetworkPanel(roadNetwork, taxi);

        frame = new JFrame(
                "Autonomous Taxi Simulation"
        );

        try {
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

        } catch (RuntimeException | Error e) {
            frame.dispose();
            throw e;
        }
    }

    public static SimulationWindow create(
            RoadNetwork roadNetwork,
            Taxi taxi,
            Runnable onUserClose
    ) {
        Objects.requireNonNull(onUserClose);

        return onEdt(() -> new SimulationWindow(
                roadNetwork,
                taxi,
                onUserClose
        ));
    }

    public void show() {

        onEdt(() -> {
            frame.setVisible(true);
            return null;
        });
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

    private static <T> T onEdt(Supplier<T> operation) {

        if (SwingUtilities.isEventDispatchThread()) {
            return operation.get();
        }

        return CompletableFuture.supplyAsync(
                operation,
                SwingUtilities::invokeLater
        ).join();
    }
}