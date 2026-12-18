package infra.controller.translator.perception;



import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import model.request.GeographicalTransportationRequest;
import model.taxi.TaxiStatus;
import model.taxi.TaxiTransportationSnapshot;

import java.util.ArrayList;
import java.util.List;

public final class TransportationPerceptTranslator {

    private TransportationPerceptTranslator() {
    }

    private static Literal createTaxiStatusPercept(TaxiStatus status) {

        String value = switch (status) {
            case AVAILABLE -> "available";
            case GOING_TO_PICKUP -> "going_to_pickup";
            case TRANSPORTING -> "transporting";
        };

        return ASSyntax.createLiteral(
                "taxi_state",
                ASSyntax.createAtom(value)
        );
    }
    private static Literal createCurrentRequestPercept(
            GeographicalTransportationRequest request
    ) {

        return ASSyntax.createLiteral(
                "current_request",
                ASSyntax.createString(request.requestId().id()),
                ASSyntax.createNumber(request.pickupNodeId()),
                ASSyntax.createNumber(request.destinationNodeId())
        );
    }
    public static List<Literal> toPercepts(
            TaxiTransportationSnapshot snapshot
    ) {
        List<Literal> percepts = new ArrayList<>();

        percepts.add(
                createTaxiStatusPercept(snapshot.status())
        );

        snapshot.currentRequest().ifPresent(
                request -> percepts.add(
                        createCurrentRequestPercept(request)
                )
        );

        return percepts;
    }
}
