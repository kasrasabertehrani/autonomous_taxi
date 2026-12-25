package application.estimation;

import model.trip.RequestId;
import model.trip.StopOrder;
import model.trip.TripRequest;
import model.trip.fare.FarePolicy;
import model.trip.planning.BruteForceTripPlanner;
import model.trip.planning.RouteEstimate;
import model.trip.planning.RouteEstimator;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/*
 Considering a simple model for a city, line based:
 0 - 1 - 2 - 3
 */
class TripEstimationServiceTest {

    private static final RequestId ID = new RequestId("request-1");

    private final RouteEstimator line = (from, to) ->
            new RouteEstimate(List.of(from, to), Math.abs(from - to) * 1000.0, Math.abs(from - to) * 60.0);

    // base fare is 2.0 plus 1.5 per km
    private final TripEstimationService service = new TripEstimationService(
            new BruteForceTripPlanner(line), new FarePolicy(200, 150));

    @Test
    void fareForCustomerOnBoardDistance() {
        // taxi at 0, pickup at 2, destination at 5: 2 km empty, then 3 km with the customer
        TripEstimate estimate = service.estimate(0, TripRequest.direct(ID, 2, 5)).orElseThrow();

        assertEquals(ID, estimate.requestId());
        assertEquals(200 + 3 * 150, estimate.fareCents());
        assertEquals(3000.0, estimate.paidDistanceMeters());
        assertEquals(2000.0, estimate.emptyDistanceMeters());
        assertEquals(5000.0, estimate.totalDistanceMeters());
    }

    @Test
    void durationTaxiBusy() {
        // 2 minutes to the pickup + 3 minutes of trip
        TripEstimate estimate = service.estimate(0, TripRequest.direct(ID, 2, 5)).orElseThrow();

        assertEquals(300.0, estimate.serviceTimeSeconds());
    }

    @Test
    void noEstimateForRejectedRequests() {
        TripRequest impossible = new TripRequest(ID, 0, 10, List.of(3L, 8L),
                List.of(new StopOrder(3, 8), new StopOrder(8, 3)));

        assertEquals(Optional.empty(), service.estimate(0, impossible));
    }
}
