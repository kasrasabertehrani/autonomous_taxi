package application.request;


import model.trip.TripRequest;

public interface GeographicalTaxiRequestDispatcher {

    boolean dispatch(
            TripRequest request
    );
}