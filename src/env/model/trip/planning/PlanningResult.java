package model.trip.planning;

import java.util.Optional;

/**
 * TODO it's a placeholder, the logic for the trip planning must be implemented.
 * It either approves a plan or rejects if non exists
 */
public record PlanningResult(Optional<TripPlan> plan, String rejectionReason) {

    public static PlanningResult of(TripPlan plan) {
        return new PlanningResult(Optional.of(plan), "");
    }

    public static PlanningResult rejected(String reason) {
        return new PlanningResult(Optional.empty(), reason);
    }

    public boolean isFeasible() {
        return plan.isPresent();
    }
}
