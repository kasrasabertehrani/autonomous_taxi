package application.request;

import model.request.GeographicalTransportationRequest;

public interface GeographicalTaxiRequestDispatcher {

    boolean dispatch(
            GeographicalTransportationRequest request
    );
}