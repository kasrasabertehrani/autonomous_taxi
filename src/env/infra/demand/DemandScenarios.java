package infra.demand;

import model.demand.ScheduledRequest;
import model.request.RequestId;
import model.trip.TripRequest;

import java.util.List;

public final class DemandScenarios {

    private static final long INITIAL_NODE = 9168219141L;

    private static final long NEAR_PICKUP = 2400707716L;
    private static final long NEAR_DESTINATION = 1455212850L;

    private static final long MEDIUM_PICKUP = 10846511251L;
    private static final long MEDIUM_DESTINATION = 9061554485L;

    private static final long LONG_PICKUP = 10909229114L;
    private static final long LONG_DESTINATION = 14098652913L;

    private static final long UNKNOWN_NODE = 9168219142L;
    private static final long UNREACHABLE_NODE = 1618801959L;

    private DemandScenarios() {
    }

    public static List<ScheduledRequest> basicTransportation() {

        return List.of(
                createRequest(
                        1, 5.0,
                        MEDIUM_PICKUP,
                        MEDIUM_DESTINATION
                )
        );
    }

    public static List<ScheduledRequest> simultaneousRequests() {

        return List.of(
                createRequest(
                        1, 5.0,
                        INITIAL_NODE,
                        NEAR_PICKUP
                ),
                createRequest(
                        2, 5.0,
                        MEDIUM_PICKUP,
                        MEDIUM_DESTINATION
                ),
                createRequest(
                        3, 5.0,
                        LONG_PICKUP,
                        LONG_DESTINATION
                )
        );
    }

    public static List<ScheduledRequest> timeBasedCollection() {

        return List.of(
                createRequest(
                        1, 5.0,
                        INITIAL_NODE,
                        NEAR_PICKUP
                ),
                createRequest(
                        2, 12.0,
                        MEDIUM_PICKUP,
                        MEDIUM_DESTINATION
                )
        );
    }

    public static List<ScheduledRequest> countBasedCollection() {

        return List.of(
                createRequest(
                        1, 5.0,
                        INITIAL_NODE,
                        NEAR_PICKUP
                ),
                createRequest(
                        2, 8.0,
                        MEDIUM_PICKUP,
                        MEDIUM_DESTINATION
                ),
                createRequest(
                        3, 11.0,
                        LONG_PICKUP,
                        LONG_DESTINATION
                )
        );
    }

    public static List<ScheduledRequest> requestsWhileBusy() {

        return List.of(
                createRequest(
                        1, 5.0,
                        LONG_PICKUP,
                        LONG_DESTINATION
                ),
                createRequest(
                        2, 40.0,
                        INITIAL_NODE,
                        NEAR_PICKUP
                ),
                createRequest(
                        3, 80.0,
                        MEDIUM_PICKUP,
                        MEDIUM_DESTINATION
                ),
                createRequest(
                        4, 300.0,
                        LONG_DESTINATION,
                        INITIAL_NODE
                )
        );
    }

    public static List<ScheduledRequest> infeasibleRequests() {

        return List.of(

                // Unknown pickup
                createRequest(
                        1, 5.0,
                        UNKNOWN_NODE,
                        NEAR_DESTINATION
                ),

                // Unknown destination
                createRequest(
                        2, 7.0,
                        INITIAL_NODE,
                        UNKNOWN_NODE
                ),

                // Known but unreachable destination
                createRequest(
                        3, 9.0,
                        INITIAL_NODE,
                        UNREACHABLE_NODE
                ),

                // Feasible request
                createRequest(
                        4, 11.0,
                        MEDIUM_PICKUP,
                        MEDIUM_DESTINATION
                )
        );
    }

    public static List<ScheduledRequest> consecutiveCustomers() {

        return List.of(
                createRequest(
                        1, 5.0,
                        INITIAL_NODE,
                        NEAR_PICKUP
                ),
                createRequest(
                        2, 120.0,
                        NEAR_PICKUP,
                        NEAR_DESTINATION
                ),
                createRequest(
                        3, 300.0,
                        MEDIUM_PICKUP,
                        MEDIUM_DESTINATION
                ),
                createRequest(
                        4, 600.0,
                        LONG_DESTINATION,
                        INITIAL_NODE
                )
        );
    }

    public static List<ScheduledRequest> noDemand() {

        return List.of();
    }

    private static ScheduledRequest createRequest(
            int id,
            double releaseTimeSeconds,
            long pickup,
            long destination
    ) {

        TripRequest request = TripRequest.direct(
                new RequestId("request-" + id),
                pickup,
                destination
        );

        return new ScheduledRequest(
                releaseTimeSeconds,
                request
        );
    }
}