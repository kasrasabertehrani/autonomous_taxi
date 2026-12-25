package infra.controller.dispatcher;

import application.estimation.TripEstimate;
import application.estimation.TripEstimateDispatcher;
import infra.controller.translator.TripEstimateMessageTranslator;

public class JasonTripEstimateDispatcher
        implements TripEstimateDispatcher {

    @Override
    public void dispatch(TripEstimate estimate) {

        JasonTaxiMessageDispatcher.sendToTaxi(
                "taxi_service",
                TripEstimateMessageTranslator
                        .toLiteral(estimate)
        );
    }
}
