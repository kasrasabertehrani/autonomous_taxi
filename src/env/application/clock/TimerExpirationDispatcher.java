package application.clock;

@FunctionalInterface
public interface TimerExpirationDispatcher {

    boolean dispatch();
}
