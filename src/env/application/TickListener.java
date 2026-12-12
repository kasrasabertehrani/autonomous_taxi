package application;

@FunctionalInterface
public interface TickListener {

    void tick(double elapsedSeconds);
}
