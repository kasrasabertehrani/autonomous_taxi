package infra.controller.translator.action;



import jason.asSyntax.StringTerm;
import jason.asSyntax.Structure;
import model.request.RequestId;
import model.trip.TripRequest;

public final class GeographicalAcceptRequestActionTranslator {

    private GeographicalAcceptRequestActionTranslator() {
    }

    public static TripRequest toRequest(
            Structure action
    ) {

        if (!"accept_request".equals(action.getFunctor())
                || action.getArity() != 3) {
            throw new IllegalArgumentException(
                    "Invalid accept_request action"
            );
        }

        if (!(action.getTerm(0) instanceof StringTerm id)) {
            throw new IllegalArgumentException(
                    "Request ID must be a string"
            );
        }

        long pickup = NodeIdTranslator.toNodeId(
                action.getTerm(1)
        );

        long destination = NodeIdTranslator.toNodeId(
                action.getTerm(2)
        );

        return TripRequest.direct(
                new RequestId(id.getString()),
                pickup,
                destination
        );
    }
}