package model.taxi;

import model.network.Route;
import model.network.RouteSegment;
import model.trip.RequestId;
import model.trip.TripRequest;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TaxiPassengerDistanceTest {

    private static final long A = 101L;
    private static final long B = 102L;
    private static final long C = 103L;
    private static final long D = 104L;
    private static final long E = 105L;

    private static final double TAXI_SPEED = 10.0;
    private static final double DELTA = 1e-9;

    @Test
    void shouldInitiallyHaveZeroPassengerDistance() {

        // Arrange
        Taxi taxi = new Taxi(A, TAXI_SPEED);

        // Assert
        assertEquals(
                0.0,
                taxi.getPassengerDistanceTravelled(),
                DELTA
        );
    }

    @Test
    void shouldNotCountDistanceTravelledTowardsPickup() {

        // Arrange
        Taxi taxi = new Taxi(A, TAXI_SPEED);

        TripRequest request = TripRequest.direct(
                new RequestId("request-1"),
                B,
                C
        );

        assertTrue(taxi.acceptRequest(request));

        // Act
        moveTaxi(taxi, A, B, 30.0);

        // Assert
        assertEquals(
                0.0,
                taxi.getPassengerDistanceTravelled(),
                DELTA
        );

        assertTrue(taxi.pickup());

        assertEquals(
                0.0,
                taxi.getPassengerDistanceTravelled(),
                DELTA
        );
    }

    @Test
    void shouldAccumulateDistanceWhileTransportingPassenger() {

        // Arrange
        Taxi taxi = taxiWithPassenger(A, B);

        assertTrue(taxi.startRoute(
                new Route(List.of(
                        new RouteSegment(A, B, 100.0)
                ))
        ));

        // Advance by 20 metres
        assertFalse(taxi.advanceMovement(2.0));

        assertEquals(
                20.0,
                taxi.getPassengerDistanceTravelled(),
                DELTA
        );

        // Advance by another 30 metres
        assertFalse(taxi.advanceMovement(3.0));

        assertEquals(
                50.0,
                taxi.getPassengerDistanceTravelled(),
                DELTA
        );
    }

    @Test
    void shouldCountOnlyActualDistanceWhenTickExceedsRouteLength() {

        // Arrange
        Taxi taxi = taxiWithPassenger(A, B);

        assertTrue(taxi.startRoute(
                new Route(List.of(
                        new RouteSegment(A, B, 50.0)
                ))
        ));

        // Available movement distance is 100 metres,
        // but the route is only 50 metres long.
        assertTrue(taxi.advanceMovement(10.0));

        // Assert
        assertEquals(
                50.0,
                taxi.getPassengerDistanceTravelled(),
                DELTA
        );
    }

    @Test
    void shouldAccumulateDistanceAcrossMultipleRouteSegments() {

        // Arrange
        Taxi taxi = taxiWithPassenger(A, D);

        Route route = new Route(List.of(
                new RouteSegment(A, B, 3.0),
                new RouteSegment(B, C, 2.0),
                new RouteSegment(C, D, 7.0)
        ));

        assertTrue(taxi.startRoute(route));

        // Advance 10 metres across three segments
        assertFalse(taxi.advanceMovement(1.0));

        assertEquals(
                10.0,
                taxi.getPassengerDistanceTravelled(),
                DELTA
        );

        // Complete the remaining 2 metres
        assertTrue(taxi.advanceMovement(0.5));

        assertEquals(
                12.0,
                taxi.getPassengerDistanceTravelled(),
                DELTA
        );

        assertEquals(D, taxi.getCurrentNode());
    }

    @Test
    void shouldPreservePassengerDistanceAcrossSeparateRoutes() {

        // Arrange
        Taxi taxi = taxiWithPassenger(A, C);

        // First journey leg
        moveTaxi(taxi, A, B, 40.0);

        assertEquals(
                40.0,
                taxi.getPassengerDistanceTravelled(),
                DELTA
        );

        // Second journey leg
        moveTaxi(taxi, B, C, 60.0);

        // Assert
        assertEquals(
                100.0,
                taxi.getPassengerDistanceTravelled(),
                DELTA
        );
    }

    @Test
    void shouldNotAccumulateDistanceWhileStationary() {

        // Arrange
        Taxi taxi = taxiWithPassenger(A, B);

        // Act
        assertFalse(taxi.advanceMovement(10.0));

        // Assert
        assertEquals(
                0.0,
                taxi.getPassengerDistanceTravelled(),
                DELTA
        );

        // Complete the route
        moveTaxi(taxi, A, B, 50.0);

        // Remain stationary at destination
        assertFalse(taxi.advanceMovement(20.0));

        assertEquals(
                50.0,
                taxi.getPassengerDistanceTravelled(),
                DELTA
        );
    }

    @Test
    void shouldHandleZeroLengthSegments() {

        // Arrange
        Taxi taxi = taxiWithPassenger(A, D);

        Route route = new Route(List.of(
                new RouteSegment(A, B, 0.0),
                new RouteSegment(B, C, 0.0),
                new RouteSegment(C, D, 50.0)
        ));

        assertTrue(taxi.startRoute(route));

        // Act
        assertTrue(taxi.advanceMovement(5.0));

        // Assert
        assertEquals(
                50.0,
                taxi.getPassengerDistanceTravelled(),
                DELTA
        );
    }

    @Test
    void shouldPreserveDistanceAfterUnsuccessfulDropOff() {

        // Arrange
        Taxi taxi = taxiWithPassenger(A, C);

        moveTaxi(taxi, A, B, 40.0);

        // Act
        boolean droppedOff = taxi.dropOff(0L);

        // Assert
        assertFalse(droppedOff);
        assertTrue(taxi.hasPassenger());

        assertEquals(
                40.0,
                taxi.getPassengerDistanceTravelled(),
                DELTA
        );
    }

    @Test
    void shouldResetPassengerDistanceAfterSuccessfulDropOff() {

        // Arrange
        Taxi taxi = taxiWithPassenger(A, B);

        moveTaxi(taxi, A, B, 50.0);

        assertEquals(
                50.0,
                taxi.getPassengerDistanceTravelled(),
                DELTA
        );

        // Act
        assertTrue(taxi.dropOff(0L));

        // Assert
        assertEquals(
                0.0,
                taxi.getPassengerDistanceTravelled(),
                DELTA
        );

        assertTrue(taxi.isAvailable());
    }

    @Test
    void shouldTrackConsecutivePassengerJourneysIndependently() {

        // First passenger
        Taxi taxi = taxiWithPassenger(A, B);

        moveTaxi(taxi, A, B, 50.0);

        assertTrue(taxi.dropOff(0L));

        // Second passenger
        TripRequest secondRequest = TripRequest.direct(
                new RequestId("request-2"),
                C,
                E
        );

        assertTrue(taxi.acceptRequest(secondRequest));

        // Travel towards the second passenger
        moveTaxi(taxi, B, C, 20.0);

        assertTrue(taxi.pickup());

        // Transport the second passenger
        moveTaxi(taxi, C, E, 30.0);

        // Assert
        assertEquals(
                30.0,
                taxi.getPassengerDistanceTravelled(),
                DELTA
        );

        assertTrue(taxi.dropOff(0L));
    }

    // Helper methods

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

        Route route = new Route(List.of(
                new RouteSegment(from, to, distance)
        ));

        assertTrue(taxi.startRoute(route));

        assertTrue(
                taxi.advanceMovement(distance / TAXI_SPEED)
        );
    }
}