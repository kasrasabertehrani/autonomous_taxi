package model.trip;

import model.request.RequestId;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/*
 Considering a simple model for a city, line based:
 0 - 1 - 2 - 3
 */
class BruteForceTripPlannerTest {

    private static final RequestId ID = new RequestId("request-1");
    private final RouteEstimator line = (from, to) ->
            // assumption here is km/min
            new RouteEstimate(List.of(from, to), Math.abs(from - to) * 1000.0, Math.abs(from - to) * 60.0);
    private final TripPlanner planner = new BruteForceTripPlanner(line);

    @Test
    void directTripGoesTaxiPickupDestination() {
        TripRequest request = new TripRequest(ID, 2, 5, List.of(), List.of());
        TripPlan plan = planner.plan(0, request).plan().orElseThrow();
        assertEquals(List.of(0L, 2L, 5L), plan.visitOrder());
        assertEquals(5000.0, plan.distanceMeters());
        assertEquals(2000.0, plan.approachDistanceMeters());
        assertEquals(3000.0, plan.paidDistanceMeters());
    }

    @Test
    void unorderedStopsAreVisitedInFastestOrder() {
        TripRequest request = new TripRequest(ID, 0, 10, List.of(8L, 3L, 5L), List.of());
        TripPlan plan = planner.plan(0, request).plan().orElseThrow();
        assertEquals(List.of(0L, 0L, 3L, 5L, 8L, 10L), plan.visitOrder());
    }

    @Test
    void orderingConstraintIsRespectedEvenIfSlower() {
        TripRequest request = new TripRequest(ID, 0, 10, List.of(3L, 8L), List.of(new StopOrder(8, 3)));
        TripPlan plan = planner.plan(0, request).plan().orElseThrow();
        assertEquals(List.of(0L, 0L, 8L, 3L, 10L), plan.visitOrder());
    }

    @Test
    void contradictingConstraintsAreRejected() {
        TripRequest request = new TripRequest(ID, 0, 10, List.of(3L, 8L),
                List.of(new StopOrder(3, 8), new StopOrder(8, 3)));
        PlanningResult result = planner.plan(0, request);
        assertFalse(result.isFeasible());
        assertTrue(result.rejectionReason().contains("contradict"));
    }

    @Test
    void replanAfterAddedStopKeepsVisitedStopsOut() {
        TripRequest request = TripRequest.ordered(ID, 0, 10, List.of(2L, 6L));
        TripRequest changed = request.apply(new TripChange.AddStop(4));
        TripPlan plan = planner.replan(3, changed, Set.of(2L)).plan().orElseThrow();
        assertEquals(List.of(3L, 4L, 6L, 10L), plan.visitOrder());
        assertEquals(0.0, plan.approachDistanceMeters());
    }

    @Test
    void moreThanThreeStopsAreRefused() {
        assertThrows(IllegalArgumentException.class,
                () -> new TripRequest(ID, 0, 10, List.of(1L, 2L, 3L, 4L), List.of()));
    }
}
