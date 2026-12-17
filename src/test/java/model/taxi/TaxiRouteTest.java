package model.taxi;



import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TaxiRouteTest {

    private static final long A = 101L;
    private static final long B = 102L;
    private static final long C = 103L;
    private static final long D = 104L;

    private static final Route ROUTE = new Route(List.of(
            new RouteSegment(A, B, 3.0),
            new RouteSegment(B, C, 2.0),
            new RouteSegment(C, D, 7.0)
    ));

    @Test
    void shouldRejectNullRoute() {

        Taxi taxi = new Taxi(A);

        assertFalse(taxi.startRoute(null));
        assertFalse(taxi.isMoving());
    }

    @Test
    void shouldRejectRouteStartingFromDifferentNode() {

        Taxi taxi = new Taxi(B);

        assertFalse(taxi.startRoute(ROUTE));
        assertFalse(taxi.isMoving());
        assertEquals(B, taxi.getCurrentNode());
    }

    @Test
    void shouldInitializeFirstMovementWhenRouteStarts() {

        Taxi taxi = new Taxi(A);

        assertTrue(taxi.startRoute(ROUTE));

        assertTrue(taxi.isMoving());
        assertEquals(A, taxi.getCurrentNode());

        assertEquals(
                new Movement(A, B, 3.0, 0.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldRejectAnotherRouteWhileMoving() {

        Taxi taxi = new Taxi(A);

        assertTrue(taxi.startRoute(ROUTE));

        taxi.advanceMovement(0.1);

        TaxiPositionSnapshot before =
                taxi.getPositionSnapshot();

        Route replacement = new Route(List.of(
                new RouteSegment(A, D, 20.0)
        ));

        assertFalse(taxi.startRoute(replacement));

        assertEquals(before, taxi.getPositionSnapshot());
    }

    @Test
    void shouldAdvanceWithinFirstSegment() {

        Taxi taxi = new Taxi(A, 10.0);

        assertTrue(taxi.startRoute(ROUTE));

        assertFalse(taxi.advanceMovement(0.2));

        assertEquals(A, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());

        assertEquals(
                new Movement(A, B, 3.0, 2.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldCarryRemainingDistanceAcrossMultipleSegments() {

        Taxi taxi = new Taxi(A, 10.0);

        assertTrue(taxi.startRoute(ROUTE));

        assertFalse(taxi.advanceMovement(1.0));

        assertEquals(C, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());

        assertEquals(
                new Movement(C, D, 7.0, 5.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldRemainMovingWhenTickEndsAtIntermediateNode() {

        Taxi taxi = new Taxi(A, 10.0);

        assertTrue(taxi.startRoute(ROUTE));

        assertFalse(taxi.advanceMovement(0.3));

        assertEquals(B, taxi.getCurrentNode());
        assertTrue(taxi.isMoving());

        assertEquals(
                new Movement(B, C, 2.0, 0.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldReportRouteCompletionOnlyOnce() {

        Taxi taxi = new Taxi(A, 10.0);

        assertTrue(taxi.startRoute(ROUTE));

        assertFalse(taxi.advanceMovement(1.0));

        assertTrue(taxi.advanceMovement(0.2));

        assertEquals(D, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
        assertTrue(taxi.getActiveMovement().isEmpty());

        assertFalse(taxi.advanceMovement(1.0));
    }

    @Test
    void shouldCompleteEntireRouteWithinSingleTick() {

        Taxi taxi = new Taxi(A, 10.0);

        assertTrue(taxi.startRoute(ROUTE));

        assertTrue(taxi.advanceMovement(2.0));

        assertEquals(D, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
    }

    @Test
    void shouldAllowNewRouteAfterPreviousRouteCompletes() {

        Taxi taxi = new Taxi(A, 10.0);

        assertTrue(taxi.startRoute(ROUTE));
        assertTrue(taxi.advanceMovement(2.0));

        Route returning = new Route(List.of(
                new RouteSegment(D, C, 7.0)
        ));

        assertTrue(taxi.startRoute(returning));

        assertEquals(
                new Movement(D, C, 7.0, 0.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldHandleZeroLengthSegments() {

        Taxi taxi = new Taxi(A, 10.0);

        Route route = new Route(List.of(
                new RouteSegment(A, B, 0.0),
                new RouteSegment(B, C, 0.0),
                new RouteSegment(C, D, 7.0)
        ));

        assertTrue(taxi.startRoute(route));

        assertFalse(taxi.advanceMovement(0.5));

        assertEquals(C, taxi.getCurrentNode());

        assertEquals(
                new Movement(C, D, 7.0, 5.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldCompleteRouteContainingOnlyZeroLengthSegments() {

        Taxi taxi = new Taxi(A, 10.0);

        Route route = new Route(List.of(
                new RouteSegment(A, B, 0.0),
                new RouteSegment(B, C, 0.0)
        ));

        assertTrue(taxi.startRoute(route));

        assertTrue(taxi.advanceMovement(0.0));

        assertEquals(C, taxi.getCurrentNode());
        assertFalse(taxi.isMoving());
    }

    @Test
    void shouldRejectSingleMovementWhileExecutingRoute() {

        Taxi taxi = new Taxi(A);

        assertTrue(taxi.startRoute(ROUTE));

        assertFalse(taxi.startMovement(
                new Movement(A, D, 20.0, 0.0)
        ));

        assertEquals(
                new Movement(A, B, 3.0, 0.0),
                taxi.getActiveMovement().orElseThrow()
        );
    }

    @Test
    void shouldRejectRouteWhileExecutingSingleMovement() {

        Taxi taxi = new Taxi(A);

        Movement movement =
                new Movement(A, D, 20.0, 0.0);

        assertTrue(taxi.startMovement(movement));

        assertFalse(taxi.startRoute(ROUTE));

        assertEquals(
                movement,
                taxi.getActiveMovement().orElseThrow()
        );
    }
}
