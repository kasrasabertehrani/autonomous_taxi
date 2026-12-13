package application;

import model.request.GeographicalTransportationRequest;

public interface GeographicalTaxiRequestDispatcher {

    boolean dispatch(
            GeographicalTransportationRequest request
    );
}