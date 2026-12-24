package model.trip.planning;

import model.trip.TripRequest;

import java.util.Set;


/*
 The contract between customer selection and trip planning.
 Customer selection calls this method.
 TODO the logic will be implemented later. For now it's brute force
 */
public interface TripPlanner {

    /*
    Plan a trip for the taxi, from pickup to destination, including stops with valid order.
    Used for evaluating a request before accepting it.
     */
    PlanningResult plan(long taxiNodeId, TripRequest request);


    /*
    Planning during the trip, after a customer requests a change or a road is closed.
     */
    PlanningResult replan(long taxiNodeId, TripRequest request, Set<Long> visitedStops);
}
