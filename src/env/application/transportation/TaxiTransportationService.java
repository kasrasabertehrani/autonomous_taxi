package application.transportation;

import application.clock.TickListener;

import model.network.Route;
import model.network.RouteFactory;
import model.network.RoadNetworkService;
import model.taxi.Taxi;
import model.trip.fare.FarePolicy;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class TaxiTransportationService
        implements TickListener {

    private final RoadNetworkService roadNetworkService;
    private final Taxi taxi;
    private final FarePolicy farePolicy;

    public TaxiTransportationService(
            RoadNetworkService roadNetworkService,
            Taxi taxi,
            FarePolicy farePolicy
    ) {

        this.roadNetworkService =
                Objects.requireNonNull(roadNetworkService);

        this.taxi = Objects.requireNonNull(taxi);

        this.farePolicy = Objects.requireNonNull(farePolicy);
    }

    public boolean startRoute(List<Long> nodeIds) {

        if (nodeIds == null) {
            return false;
        }

        List<Long> path = new ArrayList<>(nodeIds);

        Optional<List<Double>> distances =
                roadNetworkService.findPathDistances(path);

        if (distances.isEmpty()) {
            return false;
        }

        Route route = RouteFactory.create(
                path,
                distances.get()
        );

        return taxi.startRoute(route);
    }

    @Override
    public void tick(double elapsedSeconds) {

        taxi.advanceMovement(elapsedSeconds);
    }

    public boolean pickup() {

        return taxi.pickup();
    }

    public boolean dropOff() {

        synchronized (taxi) {

            double passengerDistance =
                    taxi.getPassengerDistanceTravelled();

            long fareCents =
                    farePolicy.calculateFare(passengerDistance);

            return taxi.dropOff(fareCents);
        }
    }
}