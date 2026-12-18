package infra.controller.dispatcher;

import application.request.GeographicalTaxiRequestDispatcher;
import infra.controller.translator.GeographicalRequestMessageTranslator;
import jason.asSemantics.Message;
import jason.asSyntax.Literal;
import jason.infra.local.BaseLocalMAS;
import jason.infra.local.LocalAgArch;
import model.request.GeographicalTransportationRequest;

public class JasonTaxiRequestDispatcher
        implements GeographicalTaxiRequestDispatcher {

    @Override
    public boolean dispatch(
            GeographicalTransportationRequest request
    ) {

        return sendToTaxi(
                GeographicalRequestMessageTranslator
                        .toLiteral(request)
        );
    }

    private boolean sendToTaxi(Literal content) {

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
                "taxi_service",
                "taxi",
                content
        );

        taxi.receiveMsg(message);

        return true;
    }
}