package model.trip.planning;

import model.trip.*;

import java.util.*;

// Tries every order of the stops, keeps the ones that follow the constraints and returns the fastest
// TODO: This is a placeholder, the trip planner must be implemented.

public final class BruteForceTripPlanner implements TripPlanner {

    private final RouteEstimator routes;

    public BruteForceTripPlanner(RouteEstimator routes) {
        this.routes = Objects.requireNonNull(routes);
    }

    @Override
    public PlanningResult plan(long taxiNodeId, TripRequest request) {
        RouteEstimate approach = routes.estimate(taxiNodeId, request.pickupNodeId());
        if (!approach.isReachable()) {
            return PlanningResult.rejected("It's not possible to pickup from the taxi position");
        }
        return best(request, request.pickupNodeId(), request.stops(), Set.of())
                .map(rest -> PlanningResult.of(prepend(request, taxiNodeId, approach, rest)))
                .orElseGet(() -> rejection(request, request.stops(), Set.of()));
    }

    @Override
    public PlanningResult replan(long taxiNodeId, TripRequest request, Set<Long> visitedStops) {
        List<Long> remaining = request.stops().stream()
                .filter(s -> !visitedStops.contains(s)).toList();
        return best(request, taxiNodeId, remaining, visitedStops)
                .map(PlanningResult::of)
                .orElseGet(() -> rejection(request, remaining, visitedStops));
    }

    private Optional<TripPlan> best(TripRequest request, long start, List<Long> stops, Set<Long> visited) {
        TripPlan best = null;
        for (List<Long> order : permutations(stops)) {
            if (!respectsConstraints(order, request.constraints(), visited)) {
                continue;
            }
            List<Long> visit = new ArrayList<>();
            visit.add(start);
            visit.addAll(order);
            visit.add(request.destinationNodeId());
            double distance = 0;
            double duration = 0;
            boolean reachable = true;
            for (int i = 0; i + 1 < visit.size() && reachable; i++) {
                RouteEstimate leg = routes.estimate(visit.get(i), visit.get(i + 1));
                reachable = leg.isReachable();
                distance += leg.distanceMeters();
                duration += leg.durationSeconds();
            }
            if (reachable && (best == null || duration < best.durationSeconds())) {
                best = new TripPlan(request.requestId(), visit, distance, duration, 0, 0);
            }
        }
        return Optional.ofNullable(best);
    }

    private static boolean respectsConstraints(List<Long> order, List<StopOrder> constraints, Set<Long> visited) {
        for (StopOrder c : constraints) {
            if (visited.contains(c.after()) && !visited.contains(c.before())) {
                return false;
            }
            if (visited.contains(c.before())) {
                continue;
            }
            int before = order.indexOf(c.before());
            int after = order.indexOf(c.after());
            if (before >= 0 && after >= 0 && before > after) {
                return false;
            }
        }
        return true;
    }

    private PlanningResult rejection(TripRequest request, List<Long> stops, Set<Long> visited) {
        boolean anyValidOrder = permutations(stops).stream()
                .anyMatch(o -> respectsConstraints(o, request.constraints(), visited));
        return PlanningResult.rejected(anyValidOrder
                ? "Some place of the trip is not reachable"
                : "The ordering constraints contradict each other");
    }

    private static TripPlan prepend(TripRequest request, long taxi, RouteEstimate approach, TripPlan rest) {
        List<Long> visit = new ArrayList<>();
        visit.add(taxi);
        visit.addAll(rest.visitOrder());
        return new TripPlan(request.requestId(), visit,
                approach.distanceMeters() + rest.distanceMeters(),
                approach.durationSeconds() + rest.durationSeconds(),
                approach.distanceMeters(), approach.durationSeconds());
    }

    private static List<List<Long>> permutations(List<Long> items) {
        if (items.isEmpty()) {
            return List.of(List.of());
        }
        List<List<Long>> result = new ArrayList<>();
        for (Long first : items) {
            List<Long> rest = new ArrayList<>(items);
            rest.remove(first);
            for (List<Long> tail : permutations(rest)) {
                List<Long> p = new ArrayList<>();
                p.add(first);
                p.addAll(tail);
                result.add(p);
            }
        }
        return result;
    }
}
