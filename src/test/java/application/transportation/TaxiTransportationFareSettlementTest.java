package application.transportation;

import model.network.Route;
import model.network.RouteSegment;
import model.network.RoadNetworkService;
import model.taxi.Taxi;
import model.trip.RequestId;
import model.trip.TripRequest;
import model.trip.fare.FarePolicy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class TaxiTransportationFareSettlementTest {

    private static final long A = 101L;
    private static final long B = 102L;
    private static final long C = 103L;
    private static final long D = 104L;
    private static final long E = 105L;

    private static final double TAXI_SPEED = 10.0;

    private Taxi taxi;
    private TaxiTransportationService transportationService;

    @BeforeEach
    void setUp() {

        taxi = new Taxi(A, TAXI_SPEED);

        FarePolicy farePolicy =
                new FarePolicy(200L, 150L);

        transportationService =
                new TaxiTransportationService(
                        mock(RoadNetworkService.class),
                        taxi,
                        farePolicy
                );
    }

    @Test
    void shouldCalculateFareUsingActualPassengerDistance() {

        // Arrange
        acceptRequest("request-1", B, E);

        // Unpaid approach journey
        moveTaxi(A, B, 1000.0);

        assertTrue(transportationService.pickup());

        // Passenger journey across separate routes
        moveTaxi(B, C, 500.0);
        moveTaxi(C, D, 800.0);
        moveTaxi(D, E, 1200.0);

        assertEquals(
                2500.0,
                taxi.getPassengerDistanceTravelled()
        );

        // Act
        boolean completed = transportationService.dropOff();

        // Assert
        assertTrue(completed);
        assertTrue(taxi.isAvailable());

        assertEquals(
                575L,
                taxi.getEarnedIncomeCents()
        );
    }

    @Test
    void shouldNotSettleFareBeforeSuccessfulDropOff() {

        // Arrange
        acceptRequest("request-1", A, B);

        assertTrue(transportationService.pickup());

        assertTrue(taxi.startRoute(
                new Route(List.of(
                        new RouteSegment(A, B, 1000.0)
                ))
        ));

        assertFalse(taxi.advanceMovement(50.0));

        // Attempt a premature drop-off
        assertFalse(transportationService.dropOff());

        assertEquals(0L, taxi.getEarnedIncomeCents());
        assertTrue(taxi.hasPassenger());

        assertEquals(
                500.0,
                taxi.getPassengerDistanceTravelled()
        );

        // Complete the remaining movement
        assertTrue(taxi.advanceMovement(50.0));

        // Settle fare at destination
        assertTrue(transportationService.dropOff());

        assertEquals(
                350L,
                taxi.getEarnedIncomeCents()
        );
    }

    @Test
    void shouldNotSettleFareWithoutPassenger() {

        // Act
        boolean completed = transportationService.dropOff();

        // Assert
        assertFalse(completed);
        assertEquals(0L, taxi.getEarnedIncomeCents());
    }

    @Test
    void shouldNotSettleFareTwice() {

        // Arrange
        acceptRequest("request-1", A, B);

        assertTrue(transportationService.pickup());

        moveTaxi(A, B, 1000.0);

        // First settlement
        assertTrue(transportationService.dropOff());

        assertEquals(350L, taxi.getEarnedIncomeCents());

        // Attempt second settlement
        assertFalse(transportationService.dropOff());

        assertEquals(350L, taxi.getEarnedIncomeCents());
    }

    @Test
    void shouldAccumulateFaresAcrossConsecutiveJourneys() {

        // First customer
        acceptRequest("request-1", A, B);

        assertTrue(transportationService.pickup());

        moveTaxi(A, B, 1000.0);

        assertTrue(transportationService.dropOff());

        assertEquals(350L, taxi.getEarnedIncomeCents());

        // Second customer
        acceptRequest("request-2", B, C);

        assertTrue(transportationService.pickup());

        moveTaxi(B, C, 2000.0);

        assertTrue(transportationService.dropOff());

        // Assert
        assertEquals(
                850L,
                taxi.getEarnedIncomeCents()
        );
    }

    private void acceptRequest(
            String id,
            long pickup,
            long destination
    ) {

        TripRequest request = TripRequest.direct(
                new RequestId(id),
                pickup,
                destination
        );

        assertTrue(taxi.acceptRequest(request));
    }

    private void moveTaxi(
            long from,
            long to,
            double distance
    ) {

        assertTrue(taxi.startRoute(
                new Route(List.of(
                        new RouteSegment(from, to, distance)
                ))
        ));

        assertTrue(
                taxi.advanceMovement(distance / TAXI_SPEED)
        );
    }
}