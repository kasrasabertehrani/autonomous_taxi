package application;


import model.city.CityModel;
import model.request.CancellationRequest;
import model.request.TransportationRequest;
import model.taxi.Taxi;
import model.taxi.TaxiStatus;

public class TaxiRequestService {

    private final CityModel city;
    private final TaxiRequestDispatcher dispatcher;
    private final Taxi taxi;

    public TaxiRequestService(CityModel city, TaxiRequestDispatcher dispatcher, Taxi taxi) {
        this.city = city;
        this.dispatcher = dispatcher;
        this.taxi = taxi;
    }


    public boolean processRequest(TransportationRequest request) {
        if (taxi.hasPassenger()) {
            return false;
        }
        if(request.pickup().equals(request.destination())) {
            return false;
        }
        if(!city.inBounds(request.pickup()) || !city.inBounds(request.destination())) {
            return false;
        }
        dispatcher.dispatch(request);
        return true;
    }
    public boolean processCancellation(CancellationRequest request) {

        boolean matchesCurrentRequest = taxi.getCurrentRequest()
                .map(current -> current.requestId().equals(request.requestId()))
                .orElse(false);

        if (!matchesCurrentRequest) {
            return false;
        }

        return dispatcher.dispatchCancellation(request);
    }

}
