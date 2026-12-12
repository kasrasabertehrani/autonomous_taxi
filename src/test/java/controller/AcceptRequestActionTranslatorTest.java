package controller;

import jason.asSyntax.ASSyntax;
import jason.asSyntax.Structure;
import jason.environment.grid.Location;
import model.request.RequestId;
import model.request.TransportationRequest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class AcceptRequestActionTranslatorTest {
    @Test
    void shouldTranslateAcceptanceActionIntoTransportationRequest() {
        // Arrange
        Structure action = ASSyntax.createStructure(
                "accept_request",
                ASSyntax.createString("request-1"),
                ASSyntax.createNumber(5),
                ASSyntax.createNumber(2),
                ASSyntax.createNumber(8),
                ASSyntax.createNumber(6)
        );

        TransportationRequest expected = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        // Act
        TransportationRequest result = AcceptRequestActionTranslator.toRequest(action);

        // Assert
        assertEquals(expected, result);
    }

    @Test
    void shouldRejectNonIntegerCoordinates() {
        // Arrange
        Structure action = ASSyntax.createStructure(
                "accept_request",
                ASSyntax.createString("request-1"),
                ASSyntax.createNumber(5.7),
                ASSyntax.createNumber(2),
                ASSyntax.createNumber(8),
                ASSyntax.createNumber(6)
        );

        // Act & Assert
        assertThrows(
                IllegalArgumentException.class,
                () -> AcceptRequestActionTranslator.toRequest(action)
        );
    }
}
