package controller;

import jason.asSyntax.Literal;
import jason.asSyntax.ASSyntax;
import jason.environment.grid.Location;
import model.request.TransportationRequest;

public class LocationPerceptTranslator {

    public static Literal translateLocationForTaxi(Location location) {

        return ASSyntax.createLiteral(
                "position",
                ASSyntax.createNumber(location.x),
                ASSyntax.createNumber(location.y)
        );
    }
    public static Literal translateLocationForCustomer(TransportationRequest request) {

        return ASSyntax.createLiteral(
                "request_transportation",
                ASSyntax.createString(request.requestId().id()),
                ASSyntax.createNumber(request.pickup().x),
                ASSyntax.createNumber(request.pickup().y),
                ASSyntax.createNumber(request.destination().x),
                ASSyntax.createNumber(request.destination().y)
        );
    }

}
