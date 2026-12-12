package application;

import jason.environment.grid.Location;
import model.city.CityModel;
import model.request.CancellationRequest;
import model.request.RequestId;
import model.request.TransportationRequest;
import model.taxi.Taxi;
import model.taxi.TaxiStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public class TaxiRequestServiceTest {
    private TaxiRequestService service;
    private TaxiRequestDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        Location initialTaxiLocation = new Location(5, 5);
        CityModel city = new CityModel(initialTaxiLocation);
        dispatcher = mock(TaxiRequestDispatcher.class);
        Taxi taxi = new Taxi(0L);
        service = new TaxiRequestService(city, dispatcher, taxi);

    }

    @Test
    void shouldRejectRequest_whenPickupAndDestinationAreSame() {
        Location pickup = new Location(3, 4);
        Location destination = new Location(3, 4);
        TransportationRequest request = new TransportationRequest(new RequestId("request-1"),pickup, destination);

        boolean result = service.processRequest(request);

        assertFalse(result);
    }
    @Test
    void shouldRejectRequest_whenPickupIsOutOfBounds() {
        Location pickup = new Location(-1, 4);
        Location destination = new Location(3, 4);
        TransportationRequest request = new TransportationRequest(new RequestId("request-1"),pickup, destination);

        boolean result = service.processRequest(request);

        assertFalse(result);
    }
    @Test
    void shouldRejectRequest_whenDispatcherWontWork() {
        Location pickup = new Location(3, 4);
        Location destination = new Location(3, 4);
        TransportationRequest request = new TransportationRequest(new RequestId("request-1"),pickup, destination);

        when(dispatcher.dispatch(request)).thenReturn(false);

        boolean result = service.processRequest(request);

        assertFalse(result);
    }
    @Test
    void shouldAcceptRequest_whenRequestIsValidAndDispatcherWorks() {
        Location pickup = new Location(3, 4);
        Location destination = new Location(5, 6);
        TransportationRequest request = new TransportationRequest(new RequestId("request-1"),pickup, destination);

        when(dispatcher.dispatch(request)).thenReturn(true);

        boolean result = service.processRequest(request);

        assertTrue(result);
    }

    @Test
    void shouldNotDispatchRequestWhenTaxiIsBusy() {
        // Arrange
        CityModel city = new CityModel(new Location(4, 1));
        Taxi taxi = new Taxi(0L);

        TaxiRequestDispatcher dispatcher =
                mock(TaxiRequestDispatcher.class);

        TransportationRequest originalRequest = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        TransportationRequest newRequest = new TransportationRequest(
                new RequestId("request-2"),
                new Location(3, 4),
                new Location(9, 1)
        );

        assertTrue(taxi.acceptRequest(originalRequest));

        TaxiRequestService service =
                new TaxiRequestService(city, dispatcher, taxi);

        // Act
        boolean result = service.processRequest(newRequest);

        // Assert
        assertFalse(result);

        verifyNoInteractions(dispatcher);

        assertEquals(
                Optional.of(originalRequest),
                taxi.getCurrentRequest()
        );

        assertFalse(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());

    }

    @Test
    void shouldDispatchCancellationRequest() {
        // Arrange
        CityModel city = new CityModel(new Location(4, 1));
        Taxi taxi = new Taxi(0L);

        TaxiRequestDispatcher dispatcher =
                mock(TaxiRequestDispatcher.class);

        CancellationRequest request =
                new CancellationRequest(new RequestId("request-1"));

        when(dispatcher.dispatchCancellation(request))
                .thenReturn(true);

        TaxiRequestService service =
                new TaxiRequestService(city, dispatcher, taxi);

        // Act
        boolean result = service.processCancellation(request);

        // Assert
        assertTrue(result);
        verify(dispatcher).dispatchCancellation(request);
    }
    @Test
    void shouldNotDispatchCancellationWhenTaxiIsAvailable() {
        // Arrange
        CityModel city = new CityModel(new Location(4, 1));
        Taxi taxi = new Taxi(0L);

        TaxiRequestDispatcher dispatcher =
                mock(TaxiRequestDispatcher.class);

        CancellationRequest cancellation =
                new CancellationRequest(new RequestId("request-1"));

        TaxiRequestService service =
                new TaxiRequestService(city, dispatcher, taxi);

        // Act
        boolean result = service.processCancellation(cancellation);

        // Assert
        assertFalse(result);
        verifyNoInteractions(dispatcher);
    }
    @Test
    void shouldNotDispatchCancellationForUnrelatedRequest() {
        // Arrange
        CityModel city = new CityModel(new Location(4, 1));
        Taxi taxi = new Taxi(0L);

        TaxiRequestDispatcher dispatcher =
                mock(TaxiRequestDispatcher.class);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));

        CancellationRequest cancellation =
                new CancellationRequest(new RequestId("request-2"));

        TaxiRequestService service =
                new TaxiRequestService(city, dispatcher, taxi);

        // Act
        boolean result = service.processCancellation(cancellation);

        // Assert
        assertFalse(result);
        verifyNoInteractions(dispatcher);
        assertEquals(Optional.of(request), taxi.getCurrentRequest());
    }
    @Test
    void shouldNotDispatchCancellationForCompletedRequest() {
        // Arrange
        CityModel city = new CityModel(new Location(8, 6));
        Taxi taxi = new Taxi(0L);

        TaxiRequestDispatcher dispatcher =
                mock(TaxiRequestDispatcher.class);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(request));
        assertTrue(taxi.pickup(request.pickup()));
        assertTrue(taxi.dropOff(request.destination()));

        CancellationRequest cancellation =
                new CancellationRequest(request.requestId());

        TaxiRequestService service =
                new TaxiRequestService(city, dispatcher, taxi);

        // Act
        boolean result = service.processCancellation(cancellation);

        // Assert
        assertFalse(result);
        verifyNoInteractions(dispatcher);
        assertTrue(taxi.isAvailable());

        assertEquals(
                Optional.of(request.requestId()),
                taxi.getLastCompletedRequestId()
        );
    }
}
