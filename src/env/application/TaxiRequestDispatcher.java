package application;

import model.request.CancellationRequest;
import model.request.TransportationRequest;

public interface TaxiRequestDispatcher {
    boolean dispatch(TransportationRequest request);
    boolean dispatchCancellation(CancellationRequest request);
}
