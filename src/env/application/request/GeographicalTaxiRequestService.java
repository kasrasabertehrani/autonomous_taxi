package application.request;


import model.network.RoadNetworkService;
import model.taxi.Taxi;
import model.taxi.TaxiSnapshot;
import model.taxi.TaxiStatus;
import model.time.Timer;
import model.trip.TripRequest;

import java.util.Objects;

public class GeographicalTaxiRequestService {

    private final RoadNetworkService roadNetworkService;
    private final Taxi taxi;
    private final GeographicalTaxiRequestDispatcher dispatcher;
    private final Timer timer;

    public GeographicalTaxiRequestService(
            RoadNetworkService roadNetworkService,
            Taxi taxi,
            Timer timer,
            GeographicalTaxiRequestDispatcher dispatcher
    ) {

        this.roadNetworkService = roadNetworkService;
        this.taxi = taxi;
        this.timer = Objects.requireNonNull(timer);
        this.dispatcher = dispatcher;
    }

    public boolean processRequest(TripRequest request) {
        synchronized (taxi) {

            synchronized (timer) {

                if (!timer.isReady() && !timer.isRunning()) {
                    return false;
                }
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
    }

    public boolean acceptRequest(TripRequest request) {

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