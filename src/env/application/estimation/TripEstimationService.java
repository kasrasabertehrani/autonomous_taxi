package application.estimation;

import java.util.Objects;
import java.util.Optional;

import model.trip.TripRequest;
import model.trip.fare.FarePolicy;
import model.trip.planning.TripPlan;
import model.trip.planning.TripPlanner;


/*
 Provides the estimation requested by customer selection process for ranking customers after
 the planner provides the plan for the trip.
 If the planner rejects the request no estimation will be provided.
 */
public final class TripEstimationService {

    private final TripPlanner planner;
    private final FarePolicy farePolicy;

    public TripEstimationService(TripPlanner planner, FarePolicy farePolicy) {
        this.planner = Objects.requireNonNull(planner);
        this.farePolicy = Objects.requireNonNull(farePolicy);
    }

    public Optional<TripEstimate> estimate(long taxiNodeId, TripRequest request) {
        return planner.plan(taxiNodeId, request).plan()
                .map(plan -> toEstimate(request, plan));
    }

    private TripEstimate toEstimate(TripRequest request, TripPlan plan) {
        return new TripEstimate(
                request.requestId(),
                farePolicy.calculateFare(plan.paidDistanceMeters()),
                plan.durationSeconds(),
                plan.distanceMeters(),
                plan.paidDistanceMeters(),
                plan.approachDistanceMeters());
    }
}
