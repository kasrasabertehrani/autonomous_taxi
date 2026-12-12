package controller;

import jason.asSyntax.ASSyntax;
import jason.asSyntax.Structure;
import jason.environment.grid.Location;
import model.city.CityModel;
import model.request.RequestId;
import model.request.TransportationRequest;
import model.taxi.Taxi;
import model.taxi.TaxiStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

public class TaxiEnvironmentTest {

    private CityModel city;
    private Taxi taxi;
    private TaxiEnvironment environment;

    @BeforeEach
    void setUp() {
        city = new CityModel(new Location(4, 1));
        taxi = new Taxi(0L);
        environment = new TaxiEnvironment(city, taxi);
    }

    @Test
    void shouldExecuteRequestAcceptanceAction() {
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
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertTrue(result);
        assertEquals(Optional.of(expected), taxi.getCurrentRequest());
        assertFalse(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
    }

    @Test
    void shouldReturnFalseWhenTaxiRejectsRequest() {
        // Arrange
        TransportationRequest originalRequest = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(originalRequest));

        Structure action = ASSyntax.createStructure(
                "accept_request",
                ASSyntax.createString("request-2"),
                ASSyntax.createNumber(3),
                ASSyntax.createNumber(4),
                ASSyntax.createNumber(9),
                ASSyntax.createNumber(1)
        );

        // Act
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertFalse(result);
        assertEquals(Optional.of(originalRequest), taxi.getCurrentRequest());
        assertFalse(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
    }

    @Test
    void shouldExecutePickupAction() {
        // Arrange
        CityModel city = new CityModel(new Location(5, 2));
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));

        TaxiEnvironment environment =
                new TaxiEnvironment(city, taxi);

        Structure action = ASSyntax.createStructure("pickup");

        // Act
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertTrue(result);
        assertTrue(taxi.hasPassenger());
        assertFalse(taxi.isAvailable());
        assertEquals(Optional.of(request), taxi.getCurrentRequest());
    }
    @Test
    void shouldExecuteDropOffAction() {
        // Arrange
        CityModel city = new CityModel(new Location(8, 6));
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));
        assertTrue(taxi.pickup(request.pickup()));

        TaxiEnvironment environment =
                new TaxiEnvironment(city, taxi);

        Structure action = ASSyntax.createStructure("dropoff");

        // Act
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertTrue(result);
        assertTrue(taxi.isAvailable());
        assertTrue(taxi.getCurrentRequest().isEmpty());
    }
    @Test
    void shouldRejectDropOffActionAtIncorrectLocation() {
        // Arrange
        CityModel city = new CityModel(new Location(7, 6));
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));
        assertTrue(taxi.pickup(request.pickup()));

        TaxiEnvironment environment =
                new TaxiEnvironment(city, taxi);

        Structure action = ASSyntax.createStructure("dropoff");

        // Act
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertFalse(result);
        assertTrue(taxi.hasPassenger());
        assertFalse(taxi.isAvailable());
        assertEquals(Optional.of(request), taxi.getCurrentRequest());
        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }
    @Test
    void shouldExecuteCancellationBeforePickupAction() {
        // Arrange
        CityModel city = new CityModel(new Location(4, 1));
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));

        TaxiEnvironment environment =
                new TaxiEnvironment(city, taxi);

        Structure action = ASSyntax.createStructure(
                "cancel_before_pickup",
                ASSyntax.createString("request-1")
        );

        // Act
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertTrue(result);
        assertTrue(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
        assertTrue(taxi.getCurrentRequest().isEmpty());
        assertTrue(taxi.getLastCompletedRequestId().isEmpty());
    }
    @Test
    void shouldExecuteEarlyDropOffAction() {
        // Arrange
        CityModel city = new CityModel(new Location(6, 3));
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));
        assertTrue(taxi.pickup(request.pickup()));

        TaxiEnvironment environment =
                new TaxiEnvironment(city, taxi);

        Structure action = ASSyntax.createStructure(
                "early_dropoff",
                ASSyntax.createString("request-1")
        );

        // Act
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertTrue(result);
        assertTrue(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
        assertTrue(taxi.getCurrentRequest().isEmpty());
        assertTrue(taxi.getLastCompletedRequestId().isEmpty());

        assertEquals(
                new Location(6, 3),
                city.getTaxiLocation()
        );
    }
}
