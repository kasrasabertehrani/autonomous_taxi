package model.taxi;

import model.network.Route;
import model.network.RouteSegment;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TaxiRouteTest {

    private static final long A = 101L;
    private static final long B = 102L;
    private static final long C = 103L;
    private static final long D = 104L;

    private static final double TAXI_SPEED = 10.0;

    private static final Route ROUTE = new Route(List.of(
            new RouteSegment(A, B, 3.0),
            new RouteSegment(B, C, 2.0),
            new RouteSegment(C, D, 7.0)
    ));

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
    void shouldRejectRouteStartingFromDifferentNode() {
        // Arrange
        Taxi taxi = new Taxi(B);

        // Act
        boolean result = taxi.startRoute(ROUTE);

        // Assert
        assertFalse(result);
        assertFalse(taxi.isMoving());
        assertEquals(B, taxi.getCurrentNode());
    }

    @Test
    void shouldInitializeFirstMovementWhenRouteStarts() {
        // Arrange
        Taxi taxi = new Taxi(A);

        // Act
        boolean result = taxi.startRoute(ROUTE);

        // Assert
        assertTrue(result);
        assertTrue(taxi.isMoving());
        assertEquals(A, taxi.getCurrentNode());

        assertEquals(
                new Movement(A, B, 3.0, 0.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldRejectAnotherRouteWhileMoving() {
        // Arrange
        Taxi taxi = new Taxi(A, TAXI_SPEED);

        assertTrue(taxi.startRoute(ROUTE));
        assertFalse(taxi.advanceMovement(0.1));

        TaxiPositionSnapshot before =
                taxi.getPositionSnapshot();

        Route replacement = createRoute(A, D, 20.0);

        // Act
        boolean result = taxi.startRoute(replacement);

        // Assert
        assertFalse(result);
        assertEquals(before, taxi.getPositionSnapshot());

        // Verify that the original route remains intact
        assertTrue(taxi.advanceMovement(2.0));
        assertEquals(D, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
    }

    @Test
    void shouldAdvanceWithinFirstSegment() {
        // Arrange
        Taxi taxi = new Taxi(A, TAXI_SPEED);

        assertTrue(taxi.startRoute(ROUTE));

        // Act
        boolean completed = taxi.advanceMovement(0.2);

        // Assert
        assertFalse(completed);
        assertEquals(A, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());

        assertEquals(
                new Movement(A, B, 3.0, 2.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldCarryRemainingDistanceAcrossMultipleSegments() {
        // Arrange
        Taxi taxi = new Taxi(A, TAXI_SPEED);

        assertTrue(taxi.startRoute(ROUTE));

        // Act
        boolean completed = taxi.advanceMovement(1.0);

        // Assert
        assertFalse(completed);
        assertEquals(C, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());

        assertEquals(
                new Movement(C, D, 7.0, 5.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldRemainMovingWhenTickEndsAtIntermediateNode() {
        // Arrange
        Taxi taxi = new Taxi(A, TAXI_SPEED);

        assertTrue(taxi.startRoute(ROUTE));

        // Act
        boolean completed = taxi.advanceMovement(0.3);

        // Assert
        assertFalse(completed);
        assertEquals(B, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());

        assertEquals(
                new Movement(B, C, 2.0, 0.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldReportRouteCompletionOnlyOnce() {
        // Arrange
        Taxi taxi = new Taxi(A, TAXI_SPEED);

        assertTrue(taxi.startRoute(ROUTE));

        // Act & Assert
        assertFalse(taxi.advanceMovement(1.0));
        assertTrue(taxi.advanceMovement(0.2));

        assertEquals(D, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());

        // Completion must not be reported again
        assertFalse(taxi.advanceMovement(1.0));

        assertEquals(D, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
    }

    @Test
    void shouldCompleteEntireRouteWithinSingleTick() {
        // Arrange
        Taxi taxi = new Taxi(A, TAXI_SPEED);

        assertTrue(taxi.startRoute(ROUTE));

        // Act
        boolean completed = taxi.advanceMovement(2.0);

        // Assert
        assertTrue(completed);
        assertEquals(D, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
    }

    @Test
    void shouldAllowNewRouteAfterPreviousRouteCompletes() {
        // Arrange
        Taxi taxi = new Taxi(A, TAXI_SPEED);

        assertTrue(taxi.startRoute(ROUTE));
        assertTrue(taxi.advanceMovement(2.0));

        Route returning = createRoute(D, C, 7.0);

        // Act
        boolean started = taxi.startRoute(returning);

        // Assert
        assertTrue(started);
        assertEquals(D, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());

        assertEquals(
                new Movement(D, C, 7.0, 0.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldHandleZeroLengthSegments() {
        // Arrange
        Taxi taxi = new Taxi(A, TAXI_SPEED);

        Route route = new Route(List.of(
                new RouteSegment(A, B, 0.0),
                new RouteSegment(B, C, 0.0),
                new RouteSegment(C, D, 7.0)
        ));

        assertTrue(taxi.startRoute(route));

        // Act
        boolean completed = taxi.advanceMovement(0.5);

        // Assert
        assertFalse(completed);
        assertEquals(C, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());

        assertEquals(
                new Movement(C, D, 7.0, 5.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldCompleteRouteContainingOnlyZeroLengthSegments() {
        // Arrange
        Taxi taxi = new Taxi(A, TAXI_SPEED);

        Route route = new Route(List.of(
                new RouteSegment(A, B, 0.0),
                new RouteSegment(B, C, 0.0)
        ));

        assertTrue(taxi.startRoute(route));

        // Act
        boolean completed = taxi.advanceMovement(0.0);

        // Assert
        assertTrue(completed);
        assertEquals(C, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
    }

    @Test
    void shouldNotAdvanceWhenThereIsNoActiveMovement() {
        // Arrange
        Taxi taxi = new Taxi(A, TAXI_SPEED);

        // Act
        boolean completed = taxi.advanceMovement(2.0);

        // Assert
        assertFalse(completed);
        assertEquals(A, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());
    }

    @Test
    void shouldCompleteSingleSegmentRouteWhenAdvancementExceedsRemainingDistance() {
        // Arrange
        Taxi taxi = new Taxi(A, TAXI_SPEED);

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
    void shouldAdvanceSingleSegmentRouteOverMultipleTicks() {
        // Arrange
        Taxi taxi = new Taxi(A, TAXI_SPEED);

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

    @Test
    void shouldMaintainIndependentPositionsForDifferentTaxis() {
        // Arrange
        Taxi firstTaxi = new Taxi(A, TAXI_SPEED);
        Taxi secondTaxi = new Taxi(C, TAXI_SPEED);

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

    private Route createRoute(
            long from,
            long to,
            double distance
    ) {
        return new Route(List.of(
                new RouteSegment(from, to, distance)
        ));
    }
}