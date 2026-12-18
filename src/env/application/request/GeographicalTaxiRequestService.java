package application.request;


import model.request.GeographicalTransportationRequest;
import model.service.RoadNetworkService;
import model.taxi.Taxi;
import model.taxi.TaxiSnapshot;
import model.taxi.TaxiStatus;

public class GeographicalTaxiRequestService {

    private final RoadNetworkService roadNetworkService;
    private final Taxi taxi;
    private final GeographicalTaxiRequestDispatcher dispatcher;

    public GeographicalTaxiRequestService(
            RoadNetworkService roadNetworkService,
            Taxi taxi,
            GeographicalTaxiRequestDispatcher dispatcher
    ) {
        this.roadNetworkService = roadNetworkService;
        this.taxi = taxi;
        this.dispatcher = dispatcher;
    }

    public boolean processRequest(
            GeographicalTransportationRequest request
    ) {
        synchronized (taxi) {

            TaxiSnapshot snapshot = taxi.getSnapshot();

            if (!canReceiveRequests(snapshot)) {
                return false;
            }

            if (!roadNetworkService.isRequestFeasible(
                    snapshot.position().currentNodeId(),
                    request
            )) {
                return false;
            }

            return dispatcher.dispatch(request);
        }
    }

    public boolean acceptRequest(
            GeographicalTransportationRequest request
    ) {
        synchronized (taxi) {

            if (!roadNetworkService.isRequestFeasible(
                    taxi.getCurrentNode(),
                    request
            )) {
                return false;
            }

            return taxi.acceptRequest(request);
        }
    }

    private boolean canReceiveRequests(TaxiSnapshot snapshot) {

        return snapshot.transportation().status()
                == TaxiStatus.AVAILABLE
                && snapshot.position().activeMovement().isEmpty();
    }
}