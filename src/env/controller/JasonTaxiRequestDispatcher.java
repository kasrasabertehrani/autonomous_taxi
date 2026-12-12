package controller;

import application.TaxiRequestDispatcher;
import jason.asSyntax.ASSyntax;
import model.request.CancellationRequest;
import model.request.TransportationRequest;
import jason.asSemantics.Message;
import jason.asSyntax.Literal;
import jason.infra.local.BaseLocalMAS;
import jason.infra.local.LocalAgArch;

public class JasonTaxiRequestDispatcher implements TaxiRequestDispatcher {

    @Override
    public boolean dispatch(TransportationRequest request) {

        BaseLocalMAS runner = BaseLocalMAS.getRunner();

        if (runner == null) {
            return false;
        }

        LocalAgArch taxi = runner.getAg("taxi");

        if (taxi == null || !taxi.isRunning()) {
            return false;
        }

        Literal content = LocationPerceptTranslator.translateLocationForCustomer(request);

        Message message = new Message(
                "tell",
                "taxi_service",
                "taxi",
                content
        );

        taxi.receiveMsg(message);

        return true;
    }
    @Override
    public boolean dispatchCancellation(CancellationRequest request) {

        var runner = BaseLocalMAS.getRunner();

        if (runner == null) {
            return false;
        }

        LocalAgArch taxi = runner.getAg("taxi");

        if (taxi == null || !taxi.isRunning()) {
            return false;
        }

        Literal content = ASSyntax.createLiteral(
                "cancel_transportation",
                ASSyntax.createString(request.requestId().id())
        );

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
