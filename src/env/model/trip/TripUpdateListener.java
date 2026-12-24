package model.trip;


import model.trip.planning.TripPlan;

/*
  It is notified when a change happens during the trip(by customer request or a road being closed)
  It only applies to the rest of the trip.
 */
public interface TripUpdateListener {
    void onTripUpdated(TripPlan previousPlan, TripPlan newPlan, TripChange cause);
}
