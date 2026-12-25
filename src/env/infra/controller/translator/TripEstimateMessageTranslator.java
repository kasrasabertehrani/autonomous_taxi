package infra.controller.translator;

import application.estimation.TripEstimate;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;

public final class TripEstimateMessageTranslator {

    private TripEstimateMessageTranslator() {
    }

    // request_estimate(Id, Fare, ServiceTime), the belief that customer_selection.asl uses to rank
    public static Literal toLiteral(TripEstimate estimate) {

        return ASSyntax.createLiteral(
                "request_estimate",
                ASSyntax.createString(estimate.requestId().id()),
                ASSyntax.createNumber(estimate.fareCents()),
                ASSyntax.createNumber(estimate.serviceTimeSeconds())
        );
    }
}
