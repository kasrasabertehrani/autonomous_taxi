package controller;



import jason.NoValueException;
import jason.asSyntax.*;
import jason.environment.grid.Location;
import model.request.RequestId;
import model.request.TransportationRequest;

public final class AcceptRequestActionTranslator {



    public static TransportationRequest toRequest(Structure action) {

        String id = ((StringTerm) action.getTerm(0)).getString();

        System.out.println("Received request ID: " + id);

        Location pickup = new Location(
                toCoordinate(action.getTerm(1)),
                toCoordinate(action.getTerm(2))
        );

        Location destination = new Location(
                toCoordinate(action.getTerm(3)),
                toCoordinate(action.getTerm(4))
        );

        return new TransportationRequest(
                new RequestId(id),
                pickup,
                destination
        );
    }

    private static int toCoordinate(Term term) {

        if (!term.isNumeric() || !(term instanceof NumberTerm number)) {
            throw new IllegalArgumentException(
                    "Coordinate must be numeric"
            );
        }

        try {
            double value = number.solve();

            if (value != (int) value) {
                throw new IllegalArgumentException(
                        "Coordinate must be an integer"
                );
            }

            return (int) value;

        } catch (NoValueException e) {
            throw new IllegalArgumentException(
                    "Invalid coordinate", e
            );
        }
    }



}
