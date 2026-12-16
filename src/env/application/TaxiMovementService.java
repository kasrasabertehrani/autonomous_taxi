package application;


import model.service.RoadNetworkService;
import model.taxi.Movement;
import model.taxi.Taxi;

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

    public boolean startMovement(long destinationNodeId) {

        synchronized (taxi) {

            long currentNodeId = taxi.getCurrentNode();

            Optional<Double> distance =
                    roadNetworkService.findDirectDistance(
                            currentNodeId,
                            destinationNodeId
                    );

            if (distance.isEmpty()) {
                return false;
            }

            Movement movement = new Movement(
                    currentNodeId,
                    destinationNodeId,
                    distance.get(),
                    0.0
            );

            return taxi.startMovement(movement);
        }
    }

    @Override
    public void tick(double elapsedSeconds) {
        taxi.advanceMovement(elapsedSeconds);
    }
}