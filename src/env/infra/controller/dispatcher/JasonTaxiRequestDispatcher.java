package infra.controller.dispatcher;

import application.estimation.TripEstimate;
import application.request.GeographicalTaxiRequestDispatcher;
import infra.controller.translator.GeographicalRequestMessageTranslator;
import infra.controller.translator.TripEstimateMessageTranslator;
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

    @Override
    public boolean dispatch(
            TripRequest request,
            TripEstimate estimate
    ) {

        if (!dispatch(request)) {
            return false;
        }

        return JasonTaxiMessageDispatcher.sendToTaxi(
                "taxi_service",
                TripEstimateMessageTranslator
                        .toLiteral(estimate)
        );
    }
}