package infra.controller.dispatcher;

import application.request.GeographicalTaxiRequestDispatcher;
import infra.controller.translator.GeographicalRequestMessageTranslator;
import model.trip.TripRequest;

public class JasonTaxiRequestDispatcher
        implements GeographicalTaxiRequestDispatcher {

    @Override
    public boolean dispatch(TripRequest request) {

        return JasonTaxiMessageDispatcher.sendToTaxi(
                "taxi_service",
                GeographicalRequestMessageTranslator
                        .toLiteral(request)
        );
    }
}