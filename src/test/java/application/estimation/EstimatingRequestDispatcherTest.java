package application.estimation;

import model.taxi.Taxi;
import model.trip.RequestId;
import model.trip.StopOrder;
import model.trip.TripRequest;
import model.trip.fare.FarePolicy;
import model.trip.planning.BruteForceTripPlanner;
import model.trip.planning.RouteEstimate;
import model.trip.planning.RouteEstimator;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/*
 Considering a simple model for a city, line based:
 0 - 1 - 2 - 3.
 e.g. the distance between two neighboring nodes: 1 km per minute.
 */
class EstimatingRequestDispatcherTest {

    private static final RequestId ID = new RequestId("request-1");

    private final RouteEstimator line = (from, to) ->
            new RouteEstimate(List.of(from, to), Math.abs(from - to) * 1000.0, Math.abs(from - to) * 60.0);
    private final TripEstimationService estimationService = new TripEstimationService(
            new BruteForceTripPlanner(line), new FarePolicy(200, 150));
    private final Taxi taxi = new Taxi(0, 10.0);

    // everything the two fake dispatchers receive, in order
    private final List<Object> sent = new ArrayList<>();

    private EstimatingRequestDispatcher dispatcherWhereRequestSendingReturns(boolean requestSent) {
        return new EstimatingRequestDispatcher(
                request -> {
                    sent.add(request);
                    return requestSent;
                },
                estimationService,
                taxi,
                sent::add);
    }

    @Test
    void estimateIsSentRightAfterTheRequest() {
        TripRequest request = TripRequest.direct(ID, 2, 5);

        assertTrue(dispatcherWhereRequestSendingReturns(true).dispatch(request));

        assertEquals(2, sent.size());
        assertEquals(request, sent.get(0));
        TripEstimate estimate = (TripEstimate) sent.get(1);
        assertEquals(ID, estimate.requestId());
        assertEquals(200 + 3 * 150, estimate.fareCents());
        assertEquals(300.0, estimate.serviceTimeSeconds());
    }

    @Test
    void rejectedRequestIsSentWithoutEstimate() {
        TripRequest impossible = new TripRequest(ID, 0, 10, List.of(3L, 8L),
                List.of(new StopOrder(3, 8), new StopOrder(8, 3)));

        assertTrue(dispatcherWhereRequestSendingReturns(true).dispatch(impossible));

        assertEquals(List.of(impossible), sent);
    }

    @Test
    void noEstimateWhenTheRequestWasNotSent() {
        TripRequest request = TripRequest.direct(ID, 2, 5);

        assertFalse(dispatcherWhereRequestSendingReturns(false).dispatch(request));

        assertEquals(List.of(request), sent);
    }
}
