package model.service;



import model.city.AStar;
import model.city.Edge;
import model.city.RoadNetwork;
import model.trip.TripRequest;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class RoadNetworkService {

    private final RoadNetwork roadNetwork;
    private final AStar aStar;

    public RoadNetworkService(
            RoadNetwork roadNetwork,
            AStar aStar
    ) {
        this.roadNetwork = Objects.requireNonNull(roadNetwork);
        this.aStar = Objects.requireNonNull(aStar);
    }

    public boolean isRequestFeasible(
            long taxiPosition,
            TripRequest request
    ) {
        Objects.requireNonNull(request);

        if (!request.stops().isEmpty()) {
            return false;
        }

        long pickup = request.pickupNodeId();
        long destination = request.destinationNodeId();

        if (roadNetwork.getNode(taxiPosition) == null
                || roadNetwork.getNode(pickup) == null
                || roadNetwork.getNode(destination) == null) {
            return false;
        }

        return !aStar.findPath(taxiPosition, pickup).isEmpty()
                && !aStar.findPath(pickup, destination).isEmpty();
    }

    public Optional<List<Double>> findPathDistances(
            List<Long> nodeIds
    ) {

        if (nodeIds == null) {
            return Optional.empty();
        }

        List<Long> path = new ArrayList<>(nodeIds);

        if (path.size() < 2 || path.contains(null)) {
            return Optional.empty();
        }

        List<Double> distances = new ArrayList<>();

        for (int i = 0; i < path.size() - 1; i++) {

            Optional<Edge> edge = roadNetwork.findEdge(
                    path.get(i),
                    path.get(i + 1)
            );

            if (edge.isEmpty()) {
                return Optional.empty();
            }

            distances.add(edge.get().cost());
        }

        return Optional.of(List.copyOf(distances));
    }
}
