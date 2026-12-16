package model.service;



import model.city.AStar;
import model.city.Edge;
import model.city.RoadNetwork;
import model.request.GeographicalTransportationRequest;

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
}
