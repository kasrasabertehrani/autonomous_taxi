package application.clock;

@FunctionalInterface
public interface TickListener {

    void tick(double elapsedSeconds);
}
