package model.taxi;

import model.network.Route;
import model.network.RouteSegment;
import model.trip.RequestId;
import model.trip.TripRequest;

import java.util.Objects;
import java.util.Optional;

public class Taxi {

    private static final double DEFAULT_SPEED = 10.0;

    private final double speed;


    private long currentNodeId;
    private Route activeRoute;
    private int currentSegmentIndex;
    private Movement activeMovement;

    private double passengerDistanceTravelled;
    private long earnedIncomeCents;
    private TripRequest currentRequest;
    private boolean passengerOnBoard;
    private RequestId lastCompletedRequestId;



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



    public synchronized boolean startRoute(Route route) {

        if (route == null
                || isMoving()
                || route.startNodeId() != currentNodeId) {

            return false;
        }

        activeRoute = route;
        currentSegmentIndex = 0;

        initializeCurrentMovement();

        return true;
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

        double availableDistance = speed * elapsedSeconds;

        while (true) {

            double remainingDistance =
                    activeMovement.totalDistance()
                            - activeMovement.distanceTravelled();

            if (availableDistance < remainingDistance) {

                double previousDistance =
                        activeMovement.distanceTravelled();

                activeMovement =
                        activeMovement.advance(availableDistance);

                recordPassengerDistance(
                        activeMovement.distanceTravelled()
                                - previousDistance
                );

                if (!activeMovement.isCompleted()) {
                    return false;
                }

                availableDistance = 0.0;

            } else {

                recordPassengerDistance(remainingDistance);

                availableDistance -= remainingDistance;
            }

            currentNodeId = activeMovement.toNodeId();

            currentSegmentIndex++;

            if (currentSegmentIndex
                    == activeRoute.segments().size()) {

                activeMovement = null;

                activeRoute = null;

                currentSegmentIndex = 0;

                return true;
            }

            initializeCurrentMovement();
        }
    }


    public synchronized boolean acceptRequest(
            TripRequest request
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

        passengerDistanceTravelled = 0.0;

        passengerOnBoard = true;

        return true;
    }

    public synchronized boolean dropOff(long fareCents) {

        if (fareCents < 0) {

            throw new IllegalArgumentException(
                    "Fare must not be negative"
            );
        }

        if (currentRequest == null
                || !passengerOnBoard
                || isMoving()) {

            return false;
        }

        if (currentNodeId != currentRequest.destinationNodeId()) {

            return false;
        }

        long updatedIncome = Math.addExact(
                earnedIncomeCents,
                fareCents
        );

        lastCompletedRequestId = currentRequest.requestId();

        earnedIncomeCents = updatedIncome;

        passengerOnBoard = false;
        passengerDistanceTravelled = 0.0;
        currentRequest = null;

        return true;
    }

    public synchronized double getPassengerDistanceTravelled() {
        return passengerDistanceTravelled;
    }

    public synchronized long getEarnedIncomeCents() {
        return earnedIncomeCents;
    }

    public synchronized long getCurrentNode() {
        return currentNodeId;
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

    public synchronized Optional<TripRequest> getCurrentRequest() {

        return Optional.ofNullable(currentRequest);
    }

    public synchronized Optional<RequestId> getLastCompletedRequestId() {
        return Optional.ofNullable(lastCompletedRequestId);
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



    public synchronized TaxiPositionSnapshot getPositionSnapshot() {

        return new TaxiPositionSnapshot(
                currentNodeId,
                Optional.ofNullable(activeMovement)
        );
    }

    public synchronized TaxiSnapshot getSnapshot() {

        return new TaxiSnapshot(
                getPositionSnapshot(),
                new TaxiTransportationSnapshot(
                        getStatus(),
                        Optional.ofNullable(currentRequest)
                ),
                earnedIncomeCents
        );
    }


    private void initializeCurrentMovement() {

        RouteSegment segment =
                activeRoute.segments().get(currentSegmentIndex);

        activeMovement = new Movement(
                segment.fromNodeId(),
                segment.toNodeId(),
                segment.distance(),
                0.0
        );
    }
    private void recordPassengerDistance(double distance) {

        if (passengerOnBoard) {

            passengerDistanceTravelled += distance;
        }
    }
}