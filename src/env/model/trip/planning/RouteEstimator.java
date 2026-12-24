package model.trip.planning;


/*
TODO it's a placeholder implementation for road routing.
Currently it is implemented with A* and constant speed, but
fastest route considering speed limits and traffic rules should be implemented.
 */
public interface RouteEstimator {
    RouteEstimate estimate(long fromNodeId, long toNodeId);
}
