package application.movement;

import application.clock.TickListener;
import model.network.RoadNetworkService;
import model.network.Route;
import model.network.RouteFactory;
import model.taxi.Taxi;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class TaxiMovementService implements TickListener {

    private final RoadNetworkService roadNetworkService;
    private final Taxi taxi;

    public TaxiMovementService(
            RoadNetworkService roadNetworkService,
            Taxi taxi
    ) {
        this.roadNetworkService =
                Objects.requireNonNull(roadNetworkService);

        this.taxi = Objects.requireNonNull(taxi);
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
}