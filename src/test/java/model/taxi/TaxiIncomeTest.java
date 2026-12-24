package model.taxi;

import model.network.Route;
import model.network.RouteSegment;
import model.trip.RequestId;
import model.trip.TripRequest;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TaxiIncomeTest {

    private static final long A = 101L;
    private static final long B = 102L;
    private static final long C = 103L;

    private static final double TAXI_SPEED = 10.0;

    @Test
    void shouldInitiallyHaveZeroIncome() {

        Taxi taxi = new Taxi(A, TAXI_SPEED);

        assertEquals(0L, taxi.getEarnedIncomeCents());
    }

    @Test
    void shouldCreditIncomeUponSuccessfulDropOff() {

        // Arrange
        Taxi taxi = taxiWithPassenger(A, B);

        moveTaxi(taxi, A, B, 1000.0);

        assertEquals(0L, taxi.getEarnedIncomeCents());

        // Act
        boolean completed = taxi.dropOff(350L);

        // Assert
        assertTrue(completed);
        assertEquals(350L, taxi.getEarnedIncomeCents());

        assertTrue(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
        assertTrue(taxi.getCurrentRequest().isEmpty());

        assertEquals(
                0.0,
                taxi.getPassengerDistanceTravelled()
        );
    }

    @Test
    void shouldNotCreditIncomeWithoutPassenger() {

        // Arrange
        Taxi taxi = new Taxi(A, TAXI_SPEED);

        // Act
        boolean completed = taxi.dropOff(350L);

        // Assert
        assertFalse(completed);
        assertEquals(0L, taxi.getEarnedIncomeCents());
    }

    @Test
    void shouldNotCreditIncomeAtIncorrectDestination() {

        // Arrange
        Taxi taxi = taxiWithPassenger(A, C);

        moveTaxi(taxi, A, B, 500.0);

        // Act
        boolean completed = taxi.dropOff(350L);

        // Assert
        assertFalse(completed);
        assertEquals(0L, taxi.getEarnedIncomeCents());

        assertTrue(taxi.hasPassenger());

        assertEquals(
                500.0,
                taxi.getPassengerDistanceTravelled()
        );
    }

    @Test
    void shouldNotCreditIncomeWhileMoving() {

        // Arrange
        Taxi taxi = taxiWithPassenger(A, B);

        assertTrue(taxi.startRoute(
                new Route(List.of(
                        new RouteSegment(A, B, 1000.0)
                ))
        ));

        assertFalse(taxi.advanceMovement(5.0));

        // Act
        boolean completed = taxi.dropOff(350L);

        // Assert
        assertFalse(completed);
        assertEquals(0L, taxi.getEarnedIncomeCents());

        assertTrue(taxi.isMoving());
        assertTrue(taxi.hasPassenger());
    }

    @Test
    void shouldCreditIncomeOnlyOncePerCompletedJourney() {

        // Arrange
        Taxi taxi = taxiWithPassenger(A, B);

        moveTaxi(taxi, A, B, 1000.0);

        assertTrue(taxi.dropOff(350L));

        // Act
        boolean completedAgain = taxi.dropOff(350L);

        // Assert
        assertFalse(completedAgain);
        assertEquals(350L, taxi.getEarnedIncomeCents());
    }

    @Test
    void shouldAccumulateIncomeAcrossConsecutiveJourneys() {

        // First passenger
        Taxi taxi = taxiWithPassenger(A, B);

        moveTaxi(taxi, A, B, 1000.0);

        assertTrue(taxi.dropOff(350L));

        // Second passenger
        TripRequest secondRequest = TripRequest.direct(
                new RequestId("request-2"),
                B,
                C
        );

        assertTrue(taxi.acceptRequest(secondRequest));
        assertTrue(taxi.pickup());

        moveTaxi(taxi, B, C, 2000.0);

        assertTrue(taxi.dropOff(500L));

        // Assert
        assertEquals(850L, taxi.getEarnedIncomeCents());
    }

    @Test
    void shouldRejectNegativeFareWithoutCompletingJourney() {

        // Arrange
        Taxi taxi = taxiWithPassenger(A, B);

        moveTaxi(taxi, A, B, 1000.0);

        // Act and Assert
        assertThrows(
                IllegalArgumentException.class,
                () -> taxi.dropOff(-100L)
        );

        assertEquals(0L, taxi.getEarnedIncomeCents());

        assertTrue(taxi.hasPassenger());
        assertTrue(taxi.getCurrentRequest().isPresent());

        assertEquals(
                1000.0,
                taxi.getPassengerDistanceTravelled()
        );
    }

    @Test
    void shouldPreventIncomeOverflowWithoutCompletingJourney() {

        // First passenger
        Taxi taxi = taxiWithPassenger(A, B);

        moveTaxi(taxi, A, B, 1000.0);

        assertTrue(taxi.dropOff(Long.MAX_VALUE));

        // Second passenger
        TripRequest secondRequest = TripRequest.direct(
                new RequestId("request-2"),
                B,
                C
        );

        assertTrue(taxi.acceptRequest(secondRequest));
        assertTrue(taxi.pickup());

        moveTaxi(taxi, B, C, 1000.0);

        // Act and Assert
        assertThrows(
                ArithmeticException.class,
                () -> taxi.dropOff(1L)
        );

        assertEquals(
                Long.MAX_VALUE,
                taxi.getEarnedIncomeCents()
        );

        assertTrue(taxi.hasPassenger());
        assertTrue(taxi.getCurrentRequest().isPresent());

        assertEquals(
                1000.0,
                taxi.getPassengerDistanceTravelled()
        );
    }

    private Taxi taxiWithPassenger(
            long pickup,
            long destination
    ) {

        Taxi taxi = new Taxi(pickup, TAXI_SPEED);

        TripRequest request = TripRequest.direct(
                new RequestId("request-1"),
                pickup,
                destination
        );

        assertTrue(taxi.acceptRequest(request));
        assertTrue(taxi.pickup());

        return taxi;
    }

    private void moveTaxi(
            Taxi taxi,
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