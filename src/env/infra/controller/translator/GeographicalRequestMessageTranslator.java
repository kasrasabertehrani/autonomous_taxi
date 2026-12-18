package infra.controller.translator;


import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import model.request.GeographicalTransportationRequest;

public final class GeographicalRequestMessageTranslator {

    private GeographicalRequestMessageTranslator() {
    }

    public static Literal toLiteral(
            GeographicalTransportationRequest request
    ) {

        return ASSyntax.createLiteral(
                "request_transportation",
                ASSyntax.createString(request.requestId().id()),
                ASSyntax.createNumber(request.pickupNodeId()),
                ASSyntax.createNumber(request.destinationNodeId())
        );
    }
}
