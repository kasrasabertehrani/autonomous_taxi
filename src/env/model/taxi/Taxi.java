package model.taxi;




import model.request.GeographicalTransportationRequest;
import model.request.RequestId;



import java.util.Objects;
import java.util.Optional;

public class Taxi {

    private long currentNodeId;
    private GeographicalTransportationRequest currentRequest;
    private boolean passengerOnBoard;
    private RequestId lastCompletedRequestId;
    private Movement activeMovement;

    private static final double DEFAULT_SPEED = 10.0;

    private final double speed;

    public Taxi(long initialNodeId) {
        this(initialNodeId, DEFAULT_SPEED);
    }

    public Taxi(long initialNodeId, double speed) {

        if (!Double.isFinite(speed) || speed <= 0) {
            throw new IllegalArgumentException(
                    "Taxi speed must be finite and positive"
            );
        }

        this.currentNodeId = initialNodeId;
        this.speed = speed;
    }
    public synchronized boolean advanceMovement(
            double elapsedSeconds
    ) {

        if (!Double.isFinite(elapsedSeconds)
                || elapsedSeconds < 0) {
            throw new IllegalArgumentException(
                    "Invalid elapsed time"
            );
        }

        if (activeMovement == null) {
            return false;
        }

        double distance = Math.min(
                activeMovement.totalDistance(),
                speed * elapsedSeconds
        );

        activeMovement = activeMovement.advance(distance);

        if (activeMovement.isCompleted()) {

            currentNodeId = activeMovement.toNodeId();

            activeMovement = null;

            return true;
        }

        return false;
    }

    public synchronized TaxiPositionSnapshot getPositionSnapshot() {

        return new TaxiPositionSnapshot(
                currentNodeId,
                Optional.ofNullable(activeMovement)
        );
    }

    public synchronized long getCurrentNode() {
        return currentNodeId;
    }

    public synchronized boolean startMovement(Movement movement) {

        if (movement == null) {
            return false;
        }

        if (isMoving()) {
            return false;
        }

        if (movement.fromNodeId() != currentNodeId) {
            return false;
        }

        if (movement.distanceTravelled() != 0.0) {
            return false;
        }

        this.activeMovement = movement;

        return true;
    }

    public synchronized boolean acceptRequest(
            GeographicalTransportationRequest request
    ) {
        Objects.requireNonNull(request);

        if (!isAvailable() || isMoving()) {
            return false;
        }

        currentRequest = request;

        return true;
    }



    public synchronized boolean pickup() {

        if (currentRequest == null
                || passengerOnBoard
                || isMoving()) {
            return false;
        }

        if (currentNodeId != currentRequest.pickupNodeId()) {
            return false;
        }

        passengerOnBoard = true;

        return true;
    }
    public synchronized boolean dropOff() {

        if (currentRequest == null
                || !passengerOnBoard
                || isMoving()) {
            return false;
        }

        if (currentNodeId != currentRequest.destinationNodeId()) {
            return false;
        }

        lastCompletedRequestId = currentRequest.requestId();

        passengerOnBoard = false;
        currentRequest = null;

        return true;
    }
    public synchronized TaxiStatus getStatus() {

        if (passengerOnBoard) {
            return TaxiStatus.TRANSPORTING;
        }

        if (currentRequest != null) {
            return TaxiStatus.GOING_TO_PICKUP;
        }

        return TaxiStatus.AVAILABLE;
    }
    public synchronized TaxiTransportationSnapshot getTransportationSnapshot() {

        return new TaxiTransportationSnapshot(
                getStatus(),
                Optional.ofNullable(currentRequest)
        );
    }
    public synchronized TaxiSnapshot getSnapshot() {

        return new TaxiSnapshot(
                getPositionSnapshot(),
                getTransportationSnapshot()
        );
    }


    public synchronized boolean isMoving() {
        return activeMovement != null;
    }

    public synchronized Optional<Movement> getActiveMovement() {
        return Optional.ofNullable(activeMovement);
    }
    public synchronized boolean isAvailable() {
        return currentRequest == null && !passengerOnBoard;
    }

    public synchronized boolean hasPassenger() {
        return passengerOnBoard;
    }

    public synchronized Optional<GeographicalTransportationRequest>
    getCurrentRequest() {

        return Optional.ofNullable(currentRequest);
    }
    public synchronized Optional<RequestId> getLastCompletedRequestId() {
        return Optional.ofNullable(lastCompletedRequestId);
    }


}
