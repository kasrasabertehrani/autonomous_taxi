package infra.view;

import application.clock.SimulationClock;
import application.clock.TickListener;
import application.estimation.TripEstimate;
import application.estimation.TripEstimationService;
import model.demand.ScheduledRequest;
import model.network.AStar;
import model.network.RoadNetwork;
import model.taxi.Taxi;
import model.taxi.TaxiStatus;
import model.trip.RequestId;
import model.trip.TripRequest;
import model.trip.fare.FarePolicy;
import model.trip.planning.AStarRouteEstimator;
import model.trip.planning.BruteForceTripPlanner;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/* Read-only view state: it watches the simulation and never sends commands. */
public final class ObserverModel implements TickListener {

    public enum Stage { WAITING, COLLECTING, TO_PICKUP, ON_BOARD, COMPLETE }

    public record Trip(
            int number,
            double releaseTime,
            TripRequest request,
            long fareCents,
            double serviceSeconds,
            List<Long> toPickup,
            List<Long> toDestination
    ) {
        double eurosPerMinute() {
            return fareCents / serviceSeconds * 0.6;
        }
    }

    public record Event(double time, String text) { }

    public record State(
            Stage stage,
            double time,
            double secondsLeft,
            List<Trip> received,
            Trip highlighted,
            boolean selected,
            List<Event> events
    ) { }

    private final Taxi taxi;
    private final SimulationClock clock;
    private final List<Trip> trips = new ArrayList<>();
    private final double collectionSeconds;
    private final List<Event> events = new ArrayList<>();

    private int announced;
    private Trip selected;
    private boolean pickedUp;
    private boolean completed;

    private volatile State state =
            new State(Stage.WAITING, 0, 0, List.of(), null, false, List.of());

    public ObserverModel(
            RoadNetwork roadNetwork,
            AStar aStar,
            Taxi taxi,
            SimulationClock clock,
            List<ScheduledRequest> schedule,
            FarePolicy farePolicy,
            long startNodeId,
            double taxiSpeed,
            double collectionSeconds
    ) {
        this.taxi = taxi;
        this.clock = clock;
        this.collectionSeconds = collectionSeconds;

        // The same estimation the agent receives, so both rank the same numbers
        TripEstimationService estimation = new TripEstimationService(
                new BruteForceTripPlanner(
                        new AStarRouteEstimator(roadNetwork, aStar, taxiSpeed)),
                farePolicy);

        int number = 1;
        for (ScheduledRequest scheduled : schedule) {
            TripRequest request = scheduled.request();
            TripEstimate estimate = estimation.estimate(startNodeId, request).orElse(null);
            if (estimate != null) {
                trips.add(new Trip(
                        number,
                        scheduled.releaseTimeSeconds(),
                        request,
                        estimate.fareCents(),
                        estimate.serviceTimeSeconds(),
                        aStar.findPath(startNodeId, request.pickupNodeId()),
                        aStar.findPath(request.pickupNodeId(), request.destinationNodeId())));
            }
            number++;
        }
    }

    /* All trips of the scenario, used to frame the map. */
    List<Trip> allTrips() {
        return trips;
    }

    State state() {
        return state;
    }

    @Override
    public void tick(double elapsedSeconds) {
        double now = clock.getCurrentTime();
        double firstArrival = trips.isEmpty() ? 0 : trips.get(0).releaseTime();
        double deadline = firstArrival + collectionSeconds;

        while (announced < trips.size() && trips.get(announced).releaseTime() <= now) {
            Trip trip = trips.get(announced++);
            if (announced == 1) {
                log(trip.releaseTime(), "Collection started");
            }
            log(trip.releaseTime(), "Request " + trip.number() + " received");
        }

        if (selected == null) {
            RequestId accepted = taxi.getCurrentRequest()
                    .map(TripRequest::requestId)
                    .orElse(null);
            for (Trip trip : trips) {
                if (trip.request().requestId().equals(accepted)) {
                    selected = trip;
                    log(now, "Request " + trip.number() + " selected");
                }
            }
        }

        if (selected != null && !pickedUp && taxi.hasPassenger()) {
            pickedUp = true;
            log(now, "Passenger picked up");
        }

        if (selected != null && !completed
                && taxi.getLastCompletedRequestId()
                        .filter(selected.request().requestId()::equals)
                        .isPresent()) {
            completed = true;
            log(now, "Dropped off, " + euros(taxi.getEarnedIncomeCents()));
        }

        List<Trip> received = List.copyOf(trips.subList(0, announced));
        Stage stage;
        if (completed) {
            stage = Stage.COMPLETE;
        } else if (selected != null) {
            stage = taxi.getStatus() == TaxiStatus.TRANSPORTING ? Stage.ON_BOARD : Stage.TO_PICKUP;
        } else {
            stage = received.isEmpty() ? Stage.WAITING : Stage.COLLECTING;
        }

        state = new State(
                stage,
                now,
                Math.max(0, deadline - now),
                received,
                selected != null ? selected : leader(received),
                selected != null,
                List.copyOf(events));
    }

    /* Mirrors revenue_maximization in customer_selection.asl (display only). */
    private static Trip leader(List<Trip> received) {
        Trip best = null;
        for (Trip trip : received) {
            if (best == null
                    || trip.eurosPerMinute() > best.eurosPerMinute()
                    || (trip.eurosPerMinute() == best.eurosPerMinute()
                            && trip.serviceSeconds() < best.serviceSeconds())) {
                best = trip;
            }
        }
        return best;
    }

    private void log(double time, String text) {
        events.add(new Event(time, text));
    }

    static String euros(double cents) {
        return String.format(Locale.US, "\u20ac%.2f", cents / 100.0);
    }
}
