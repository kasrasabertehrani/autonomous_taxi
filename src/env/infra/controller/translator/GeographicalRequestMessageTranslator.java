package infra.controller.translator;

import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import model.trip.TripRequest;

public final class GeographicalRequestMessageTranslator {

    private GeographicalRequestMessageTranslator() {
    }

    public static Literal toLiteral(TripRequest request) {

        return ASSyntax.createLiteral(
                "request_transportation",
                ASSyntax.createString(request.requestId().id()),
                ASSyntax.createNumber(request.pickupNodeId()),
                ASSyntax.createNumber(request.destinationNodeId())
        );
    }
}