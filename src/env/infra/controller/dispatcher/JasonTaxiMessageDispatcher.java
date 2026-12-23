package infra.controller.dispatcher;

import jason.asSemantics.Message;
import jason.asSyntax.Literal;
import jason.infra.local.BaseLocalMAS;
import jason.infra.local.LocalAgArch;

final class JasonTaxiMessageDispatcher {

    private JasonTaxiMessageDispatcher() {
    }

    static boolean sendToTaxi(
            String sender,
            Literal content
    ) {

        BaseLocalMAS runner = BaseLocalMAS.getRunner();

        if (runner == null) {
            return false;
        }

        LocalAgArch taxi = runner.getAg("taxi");

        if (taxi == null || !taxi.isRunning()) {
            return false;
        }

        Message message = new Message(
                "tell",
                sender,
                "taxi",
                content
        );

        taxi.receiveMsg(message);

        return true;
    }
}