package model.time;

public final class Timer {

    private final double deadline;

    private double elapsedTime;
    private TimerStatus status;

    public Timer(double deadline) {

        if (!Double.isFinite(deadline)
                || deadline <= 0.0) {

            throw new IllegalArgumentException(
                    "Timer deadline must be finite and positive"
            );
        }

        this.deadline = deadline;
        this.status = TimerStatus.READY;
    }

    public synchronized boolean start() {

        if (!isReady()) {
            return false;
        }

        status = TimerStatus.RUNNING;

        return true;
    }

    public synchronized void reset() {

        elapsedTime = 0.0;
        status = TimerStatus.READY;
    }

    public synchronized void close() {

        if (isReady() || isRunning()) {
            status = TimerStatus.CLOSED;
        }
    }

    public synchronized boolean advanceTime(
            double elapsedSeconds
    ) {

        if (!Double.isFinite(elapsedSeconds)
                || elapsedSeconds < 0.0) {

            throw new IllegalArgumentException(
                    "Invalid elapsed time"
            );
        }

        if (!isRunning()) {
            return false;
        }

        elapsedTime = Math.min(
                deadline,
                elapsedTime + elapsedSeconds
        );

        if (elapsedTime >= deadline) {

            status = TimerStatus.COMPLETED;

            return true;
        }

        return false;
    }

    public synchronized boolean isReady() {
        return status == TimerStatus.READY;
    }

    public synchronized boolean isRunning() {
        return status == TimerStatus.RUNNING;
    }

    public synchronized boolean isCompleted() {
        return status == TimerStatus.COMPLETED;
    }

    public synchronized boolean isClosed() {
        return status == TimerStatus.CLOSED;
    }

    public double getDeadline() {
        return deadline;
    }

    public synchronized double getElapsedTime() {
        return elapsedTime;
    }
}