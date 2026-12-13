package application;

import model.city.AStar;
import model.city.RoadNetwork;
import model.request.GeographicalTransportationRequest;
import model.taxi.Taxi;

public class GeographicalTaxiRequestService {

    private final RoadNetwork roadNetwork;
    private final Taxi taxi;
    private final AStar aStar;
    private final GeographicalTaxiRequestDispatcher dispatcher;

    public GeographicalTaxiRequestService(
            RoadNetwork roadNetwork,
            Taxi taxi,
            AStar aStar,
            GeographicalTaxiRequestDispatcher dispatcher
    ) {
        this.roadNetwork = roadNetwork;
        this.taxi = taxi;
        this.aStar = aStar;
        this.dispatcher = dispatcher;
    }

    public boolean processRequest(
            GeographicalTransportationRequest request
    ) {

        if (!hasValidNodes(request)) {
            return false;
        }

        return dispatcher.dispatch(request);
    }

    public boolean acceptRequest(
            GeographicalTransportationRequest request
    ) {

        if (taxi.isMoving()) {
            return false;
        }

        if (!hasValidNodes(request)) {
            return false;
        }

        if (aStar.findPath(
                taxi.getCurrentNode(),
                request.pickupNodeId()
        ).isEmpty()) {
            return false;
        }

        if (aStar.findPath(
                request.pickupNodeId(),
                request.destinationNodeId()
        ).isEmpty()) {
            return false;
        }

        return taxi.acceptRequest(request);
    }

    private boolean hasValidNodes(
            GeographicalTransportationRequest request
    ) {

        return roadNetwork.getNode(request.pickupNodeId()) != null
                && roadNetwork.getNode(request.destinationNodeId()) != null;
    }
}