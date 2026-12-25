package application.estimation;

import application.request.GeographicalTaxiRequestDispatcher;
import model.taxi.Taxi;
import model.trip.TripRequest;

import java.util.Objects;

/*
 Overrides the request dispatcher to include trip estimation for the customer selection.
 */
public final class EstimatingRequestDispatcher implements GeographicalTaxiRequestDispatcher {

    private final GeographicalTaxiRequestDispatcher requestDispatcher;
    private final TripEstimationService estimationService;
    private final Taxi taxi;
    private final TripEstimateDispatcher estimateDispatcher;

    public EstimatingRequestDispatcher(
            GeographicalTaxiRequestDispatcher requestDispatcher,
            TripEstimationService estimationService,
            Taxi taxi,
            TripEstimateDispatcher estimateDispatcher
    ) {
        this.requestDispatcher = Objects.requireNonNull(requestDispatcher);
        this.estimationService = Objects.requireNonNull(estimationService);
        this.taxi = Objects.requireNonNull(taxi);
        this.estimateDispatcher = Objects.requireNonNull(estimateDispatcher);
    }

    @Override
    public boolean dispatch(TripRequest request) {
        boolean sent = requestDispatcher.dispatch(request);
        if (sent) {
            estimationService.estimate(taxi.getCurrentNode(), request)
                    .ifPresent(estimateDispatcher::dispatch);
        }
        return sent;
    }
}
