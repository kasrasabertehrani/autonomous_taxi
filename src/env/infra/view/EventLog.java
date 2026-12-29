package infra.view;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;

/* Everything that happened in the observer run, in order. Read by the log panel. */
public final class EventLog {

    public enum Kind { MESSAGE, BELIEF, ACTION, PRINT }

    public record Entry(double time, Kind kind, String text, long addedAt) { }

    private static final List<Entry> ENTRIES = new ArrayList<>();
    private static volatile DoubleSupplier clock = () -> 0;

    private EventLog() {
    }

    public static synchronized void start(DoubleSupplier simulationClock) {
        clock = simulationClock;
        ENTRIES.clear();
    }

    public static synchronized void add(Kind kind, String text) {
        double time = clock.getAsDouble();
        ENTRIES.add(new Entry(time, kind, text, System.nanoTime()));
    }

    static synchronized List<Entry> entries() {
        return List.copyOf(ENTRIES);
    }
}
