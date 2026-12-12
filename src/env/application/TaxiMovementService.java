package application;

import model.city.Edge;
import model.city.RoadNetwork;
import model.taxi.Movement;
import model.taxi.Taxi;

import java.util.Optional;


import java.util.Objects;
import java.util.Optional;

public class TaxiMovementService implements TickListener {

    private final RoadNetwork roadNetwork;
    private final Taxi taxi;

    public TaxiMovementService(
            RoadNetwork roadNetwork,
            Taxi taxi
    ) {
        this.roadNetwork = Objects.requireNonNull(roadNetwork);
        this.taxi = Objects.requireNonNull(taxi);
    }

    public synchronized boolean startMovement(
            long destinationNodeId
    ) {

        long currentNodeId = taxi.getCurrentNode();

        Optional<Edge> connectingEdge = roadNetwork.findEdge(
                currentNodeId,
                destinationNodeId
        );

        if (connectingEdge.isEmpty()) {
            return false;
        }

        Movement movement = new Movement(
                currentNodeId,
                destinationNodeId,
                connectingEdge.get().cost(),
                0.0
        );

        return taxi.startMovement(movement);
    }

    @Override
    public synchronized void tick(double elapsedSeconds) {

        taxi.advanceMovement(elapsedSeconds);
    }
}
