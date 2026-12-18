package application.clock;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

public class SimulationClock {

    private volatile double currentTime;

    private final Set<TickListener> listeners = new LinkedHashSet<>();

    public void addListener(TickListener listener) {

        Objects.requireNonNull(listener);

        if (!listeners.add(listener)) {
            throw new IllegalArgumentException(
                    "Listener already added"
            );
        }
    }

    public void tick(double elapsedSeconds) {

        if(!Double.isFinite(elapsedSeconds) || elapsedSeconds <= 0.0) {
            throw new IllegalArgumentException("Invalid tick duration");
        }
        currentTime += elapsedSeconds;

        for (TickListener listener : listeners) {
            listener.tick(elapsedSeconds);
        }
    }

    public double getCurrentTime() {
        return currentTime;

    }
}
