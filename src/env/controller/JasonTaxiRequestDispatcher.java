package controller;

import application.TaxiRequestDispatcher;
import application.GeographicalTaxiRequestDispatcher;
import jason.asSemantics.Message;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.infra.local.BaseLocalMAS;
import jason.infra.local.LocalAgArch;
import model.request.CancellationRequest;
import model.request.TransportationRequest;
import model.request.GeographicalTransportationRequest;

public class JasonTaxiRequestDispatcher
        implements TaxiRequestDispatcher,
        GeographicalTaxiRequestDispatcher {

    @Override
    public boolean dispatch(TransportationRequest request) {

        return sendToTaxi(
                LocationPerceptTranslator
                        .translateLocationForCustomer(request)
        );
    }

    @Override
    public boolean dispatch(
            GeographicalTransportationRequest request
    ) {

        return sendToTaxi(
                GeographicalRequestMessageTranslator
                        .toLiteral(request)
        );
    }

    @Override
    public boolean dispatchCancellation(
            CancellationRequest request
    ) {

        Literal content = ASSyntax.createLiteral(
                "cancel_transportation",
                ASSyntax.createString(request.requestId().id())
        );

        return sendToTaxi(content);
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