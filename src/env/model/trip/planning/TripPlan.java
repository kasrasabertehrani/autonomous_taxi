package model.trip.planning;

import model.trip.RequestId;

import java.util.List;


/*
The plan for the trip:
The order that stops are served.
 */
public record TripPlan(
        RequestId requestId,
        List<Long> visitOrder,
        double distanceMeters,
        double durationSeconds,
        double approachDistanceMeters, //distance driven without a customer(taxi position to pickup)
        double approachDurationSeconds //duration driven without a customer(zero if customer is on board)
) {
    public TripPlan {
        visitOrder = List.copyOf(visitOrder);
    }

    // The customer shouldn't pay for the trip of the taxi to pickup point
    public double paidDistanceMeters() {
        return distanceMeters - approachDistanceMeters;
    }
}
