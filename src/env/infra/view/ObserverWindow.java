package infra.view;

import model.network.RoadNetwork;
import model.taxi.Taxi;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

public final class ObserverWindow implements AutoCloseable {

    private final JFrame frame;
    private final ObserverPanel panel;

    private ObserverWindow(ObserverModel model, RoadNetwork roadNetwork, Taxi taxi) {
        panel = new ObserverPanel(model, roadNetwork, taxi);
        frame = new JFrame("Autonomous Taxi - Observer view");
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setContentPane(panel);
        frame.pack();
        frame.setLocationRelativeTo(null);
    }

    public static ObserverWindow create(ObserverModel model, RoadNetwork roadNetwork, Taxi taxi) {
        ObserverWindow[] result = new ObserverWindow[1];
        try {
            SwingUtilities.invokeAndWait(
                    () -> result[0] = new ObserverWindow(model, roadNetwork, taxi));
        } catch (Exception e) {
            throw new IllegalStateException("Could not create observer window", e);
        }
        return result[0];
    }

    public void show() {
        SwingUtilities.invokeLater(() -> frame.setVisible(true));
    }

    public void requestRepaint() {
        panel.repaint();
    }

    @Override
    public void close() {
        SwingUtilities.invokeLater(frame::dispose);
    }
}
