package application.clock;

import model.time.Timer;

import java.util.Objects;

public final class SimulationTimerService implements TickListener {

    private final Timer timer;
    private final TimerExpirationDispatcher dispatcher;

    private boolean expirationNotificationPending;

    public SimulationTimerService(
            Timer timer,
            TimerExpirationDispatcher dispatcher
    ) {

        this.timer = Objects.requireNonNull(timer);
        this.dispatcher = Objects.requireNonNull(dispatcher);
    }

    public synchronized boolean startTimer() {

        return timer.start();
    }

    public synchronized void resetTimer() {

        timer.reset();

        expirationNotificationPending = false;
    }

    public synchronized void closeTimer() {

        timer.close();
    }

    @Override
    public synchronized void tick(double elapsedSeconds) {

        if (timer.advanceTime(elapsedSeconds)) {

            expirationNotificationPending = true;
        }

        if (expirationNotificationPending) {

            expirationNotificationPending =
                    !dispatcher.dispatch();
        }
    }

    public synchronized boolean isReady() {

        return timer.isReady();
    }

    public synchronized boolean isRunning() {

        return timer.isRunning();
    }

    public synchronized boolean isCompleted() {

        return timer.isCompleted();
    }

    public synchronized boolean isClosed() {

        return timer.isClosed();
    }
}