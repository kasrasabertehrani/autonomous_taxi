package application.clock;

import model.time.Timer;

import java.util.Objects;

public final class SimulationTimerService implements TickListener {

    private final Timer timer;

    public SimulationTimerService(Timer timer) {

        this.timer = Objects.requireNonNull(timer);
    }

    public boolean startTimer() {
        return timer.start();
    }

    public void resetTimer() {
        timer.reset();
    }

    public void closeTimer() {
        timer.close();
    }

    @Override
    public void tick(double elapsedSeconds) {

        timer.advanceTime(elapsedSeconds);
    }

    public boolean isReady() {
        return timer.isReady();
    }

    public boolean isRunning() {
        return timer.isRunning();
    }

    public boolean isCompleted() {
        return timer.isCompleted();
    }

    public boolean isClosed() {
        return timer.isClosed();
    }
}