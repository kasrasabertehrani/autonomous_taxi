package model.service;



import model.city.AStar;
import model.city.Edge;
import model.city.RoadNetwork;
import model.request.GeographicalTransportationRequest;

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
            GeographicalTransportationRequest request
    ) {
        Objects.requireNonNull(request);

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
    public Optional<Double> findDirectDistance(
            long fromNodeId,
            long toNodeId
    ) {
        return roadNetwork.findEdge(fromNodeId, toNodeId)
                .map(Edge::cost);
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

            Optional<Double> distance = findDirectDistance(
                    path.get(i),
                    path.get(i + 1)
            );

            if (distance.isEmpty()) {
                return Optional.empty();
            }

            distances.add(distance.get());
        }

        return Optional.of(List.copyOf(distances));
    }
}
