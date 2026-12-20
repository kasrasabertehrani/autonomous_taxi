package model.trip;

import model.request.GeographicalTransportationRequest;
import model.request.RequestId;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;


/*
Customer requests including pickup, destination and stops during the trip.
The stops might include constraints between them requested by the customer.
The stops without constraints might be visited in any order.
 */
public record TripRequest(
        RequestId requestId,
        long pickupNodeId,
        long destinationNodeId,
        List<Long> stops,
        List<StopOrder> constraints
) {
    public static final int MAX_STOPS = 3;

    public TripRequest {
        Objects.requireNonNull(requestId);
        stops = List.copyOf(stops);
        constraints = List.copyOf(constraints);
        if (stops.size() > MAX_STOPS) {
            throw new IllegalArgumentException("At most " + MAX_STOPS + " intermediate stops");
        }
        if (stops.stream().distinct().count() != stops.size()) {
            throw new IllegalArgumentException("Duplicate stop");
        }
        for (StopOrder c : constraints) {
            if (!stops.contains(c.before()) || !stops.contains(c.after())) {
                throw new IllegalArgumentException("Constraint refers to an unknown stop: " + c);
            }
        }
    }

    // A trip plan without stops in between.
    public static TripRequest direct(GeographicalTransportationRequest request) {
        return new TripRequest(request.requestId(), request.pickupNodeId(),
                request.destinationNodeId(), List.of(), List.of());
    }
    public static TripRequest direct(
            RequestId requestId,
            long pickupNodeId,
            long destinationNodeId
    ) {

        return new TripRequest(
                requestId,
                pickupNodeId,
                destinationNodeId,
                List.of(),
                List.of()
        );
    }

    // Stops in specific order
    public static TripRequest ordered(RequestId id, long pickup, long destination, List<Long> stops) {
        List<StopOrder> chain = new ArrayList<>();
        for (int i = 0; i + 1 < stops.size(); i++) {
            chain.add(new StopOrder(stops.get(i), stops.get(i + 1)));
        }
        return new TripRequest(id, pickup, destination, stops, chain);
    }

    // Request after a customer applies changes during the trip
    public TripRequest apply(TripChange change) {
        List<Long> newStops = new ArrayList<>(stops);
        List<StopOrder> newConstraints = new ArrayList<>(constraints);
        switch (change) {
            case TripChange.AddStop add -> {
                newStops.add(add.stopNodeId());
                newConstraints.addAll(add.constraints());
            }
            case TripChange.RemoveStop remove -> {
                newStops.remove(remove.stopNodeId());
                newConstraints.removeIf(c -> c.before() == remove.stopNodeId()
                        || c.after() == remove.stopNodeId());
            }
            case TripChange.RoadClosed closed -> {
                return this;
            }
        }
        return new TripRequest(requestId, pickupNodeId, destinationNodeId, newStops, newConstraints);
    }
}
