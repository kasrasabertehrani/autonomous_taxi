package controller;

import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.environment.grid.Location;
import model.request.RequestId;
import model.request.TransportationRequest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LocationPerceptTranslatorTest {

    @Test
    void shouldTranslateLocationToPositionPercept() {
        // Arrange
        Location location = new Location(3, 5);


        // Act
        Literal percept = LocationPerceptTranslator.translateLocationForTaxi(location);

        // Assert
        assertEquals(
                Literal.parseLiteral("position(3,5)"),
                percept
        );
    }



        @Test
        void shouldTranslateTransportationRequestIntoLiteral() {
            // Arrange
            RequestId id = new RequestId("request-1");

            TransportationRequest request = new TransportationRequest(
                    id,
                    new Location(5, 2),
                    new Location(8, 6)
            );

            Literal expected = ASSyntax.createLiteral(
                    "request_transportation",
                    ASSyntax.createString(id.toString()),
                    ASSyntax.createNumber(5),
                    ASSyntax.createNumber(2),
                    ASSyntax.createNumber(8),
                    ASSyntax.createNumber(6)
            );

            // Act
            Literal result = LocationPerceptTranslator
                    .translateLocationForCustomer(request);

            // Assert
            assertEquals(expected, result);
        }

}
