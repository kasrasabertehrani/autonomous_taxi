package application.request;


import application.estimation.TripEstimate;
import model.trip.TripRequest;

public interface GeographicalTaxiRequestDispatcher {

    boolean dispatch(
            TripRequest request
    );

    boolean dispatch(
            TripRequest request,
            TripEstimate estimate
    );
}