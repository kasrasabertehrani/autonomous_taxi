package application.request;

import application.estimation.TripEstimate;
import application.estimation.TripEstimationService;
import model.network.RoadNetworkService;
import model.taxi.Taxi;
import model.taxi.TaxiSnapshot;
import model.taxi.TaxiStatus;
import model.time.Timer;
import model.trip.TripRequest;

import java.util.Objects;
import java.util.Optional;

public class GeographicalTaxiRequestService {

    private final RoadNetworkService roadNetworkService;
    private final Taxi taxi;
    private final Timer timer;
    private final GeographicalTaxiRequestDispatcher dispatcher;
    private final TripEstimationService estimationService;

    // Temporary constructor for existing tests
    public GeographicalTaxiRequestService(
            RoadNetworkService roadNetworkService,
            Taxi taxi,
            Timer timer,
            GeographicalTaxiRequestDispatcher dispatcher
    ) {

        this(
                roadNetworkService,
                taxi,
                timer,
                dispatcher,
                null
        );
    }

    public GeographicalTaxiRequestService(
            RoadNetworkService roadNetworkService,
            Taxi taxi,
            Timer timer,
            GeographicalTaxiRequestDispatcher dispatcher,
            TripEstimationService estimationService
    ) {

        this.roadNetworkService = roadNetworkService;
        this.taxi = taxi;
        this.timer = Objects.requireNonNull(timer);
        this.dispatcher = dispatcher;
        this.estimationService = estimationService;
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

                long currentNodeId =
                        snapshot.position().currentNodeId();

                if (!roadNetworkService.isRequestFeasible(
                        currentNodeId,
                        request
                )) {
                    return false;
                }

                // Temporary compatibility with existing tests
                if (estimationService == null) {
                    return dispatcher.dispatch(request);
                }

                Optional<TripEstimate> estimate =
                        estimationService.estimate(
                                currentNodeId,
                                request
                        );

                return estimate.filter(tripEstimate -> dispatcher.dispatch(
                        request,
                        tripEstimate
                )).isPresent();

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