package model.taxi;

import model.network.Route;
import model.network.RouteSegment;


import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TaxiMovementTest {

    private static final long A = 101L;
    private static final long B = 102L;
    private static final long C = 103L;

    @Test
    void shouldRejectNullRoute() {
        // Arrange
        Taxi taxi = new Taxi(A);

        // Act
        boolean result = taxi.startRoute(null);

        // Assert
        assertFalse(result);
        assertFalse(taxi.isMoving());
    }

    @Test
    void shouldRejectRouteFromDifferentNode() {
        // Arrange
        Taxi taxi = new Taxi(A);

        Route route = createRoute(B, C, 50.0);

        // Act
        boolean result = taxi.startRoute(route);

        // Assert
        assertFalse(result);
        assertFalse(taxi.isMoving());
        assertEquals(A, taxi.getCurrentNode());
    }

    @Test
    void shouldStartRouteWithNoProgress() {
        // Arrange
        Taxi taxi = new Taxi(A);

        Route route = createRoute(A, B, 50.0);

        // Act
        boolean result = taxi.startRoute(route);

        // Assert
        assertTrue(result);
        assertTrue(taxi.isMoving());
        assertEquals(A, taxi.getCurrentNode());

        assertEquals(
                new Movement(A, B, 50.0, 0.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldNotReplaceExistingRoute() {
        // Arrange
        Taxi taxi = new Taxi(A);

        Route original = createRoute(A, B, 50.0);
        Route replacement = createRoute(A, C, 30.0);

        assertTrue(taxi.startRoute(original));

        // Act
        boolean result = taxi.startRoute(replacement);

        // Assert
        assertFalse(result);

        assertEquals(
                new Movement(A, B, 50.0, 0.0),
                taxi.getActiveMovement().orElseThrow()
        );

        assertTrue(taxi.isMoving());
        assertEquals(A, taxi.getCurrentNode());
    }

    @Test
    void shouldCompleteRouteWhenAdvancementExceedsRemainingDistance() {
        // Arrange
        Taxi taxi = new Taxi(A, 10.0);

        assertTrue(taxi.startRoute(
                createRoute(A, B, 50.0)
        ));

        // Act
        boolean completed = taxi.advanceMovement(6.0);

        // Assert
        assertTrue(completed);
        assertEquals(B, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
    }

    @Test
    void shouldNotAdvanceWhenThereIsNoActiveMovement() {
        // Arrange
        Taxi taxi = new Taxi(A, 10.0);

        // Act
        boolean completed = taxi.advanceMovement(2.0);

        // Assert
        assertFalse(completed);
        assertEquals(A, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
    }

    @Test
    void shouldAllowNewRouteAfterPreviousRouteCompletes() {
        // Arrange
        Taxi taxi = new Taxi(A, 10.0);

        assertTrue(taxi.startRoute(
                createRoute(A, B, 50.0)
        ));

        assertTrue(taxi.advanceMovement(5.0));

        // Act
        boolean started = taxi.startRoute(
                createRoute(B, C, 30.0)
        );

        // Assert
        assertTrue(started);
        assertEquals(B, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());

        assertEquals(
                new Movement(B, C, 30.0, 0.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldMaintainIndependentPositionsForDifferentTaxis() {
        // Arrange
        Taxi firstTaxi = new Taxi(A, 10.0);
        Taxi secondTaxi = new Taxi(C, 10.0);

        // Act
        assertTrue(firstTaxi.startRoute(
                createRoute(A, B, 50.0)
        ));

        assertTrue(firstTaxi.advanceMovement(5.0));

        // Assert
        assertEquals(B, firstTaxi.getCurrentNode());
        assertEquals(C, secondTaxi.getCurrentNode());

        assertFalse(firstTaxi.isMoving());
        assertFalse(secondTaxi.isMoving());

        assertTrue(secondTaxi.getActiveMovement().isEmpty());
    }

    @Test
    void shouldAdvanceMovementAndReportCompletionOnlyOnce() {
        // Arrange
        Taxi taxi = new Taxi(A, 10.0);

        assertTrue(taxi.startRoute(
                createRoute(A, B, 50.0)
        ));

        // Advance by 20 metres
        assertFalse(taxi.advanceMovement(2.0));

        assertEquals(
                new Movement(A, B, 50.0, 20.0),
                taxi.getActiveMovement().orElseThrow()
        );

        assertEquals(A, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());

        // Accumulate another 10 metres
        assertFalse(taxi.advanceMovement(1.0));

        assertEquals(
                new Movement(A, B, 50.0, 30.0),
                taxi.getActiveMovement().orElseThrow()
        );

        assertEquals(A, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());

        // Complete the route
        assertTrue(taxi.advanceMovement(2.0));

        assertEquals(B, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());

        // Completion must not be reported again
        assertFalse(taxi.advanceMovement(1.0));

        assertEquals(B, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
    }

    private Route createRoute(long from, long to, double distance) {
        return new Route(List.of(
                new RouteSegment(from, to, distance)
        ));
    }
}