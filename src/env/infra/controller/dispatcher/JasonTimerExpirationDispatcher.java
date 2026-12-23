package infra.controller.dispatcher;

import application.clock.TimerExpirationDispatcher;
import jason.asSyntax.ASSyntax;

public final class JasonTimerExpirationDispatcher
        implements TimerExpirationDispatcher {

    @Override
    public boolean dispatch() {

        return JasonTaxiMessageDispatcher.sendToTaxi(
                "timer_service",
                ASSyntax.createLiteral("timer_expired")
        );
    }
}