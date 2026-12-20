package model.trip;

import java.util.List;

// A Change during the trip requested by the customer
public sealed interface TripChange {

    record AddStop(long stopNodeId, List<StopOrder> constraints) implements TripChange {
        public AddStop {
            constraints = List.copyOf(constraints);
        }

        public AddStop(long stopNodeId) {
            this(stopNodeId, List.of());
        }
    }

    record RemoveStop(long stopNodeId) implements TripChange {}

    // It's not asked by the customer, but the route was closed.
    record RoadClosed(long fromNodeId, long toNodeId) implements TripChange {}
}
