package application;

import model.taxi.Taxi;

public interface TaxiMovement {

    boolean startMovement(Taxi taxi, long destinationNodeId);
}
