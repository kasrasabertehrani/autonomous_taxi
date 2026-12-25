package application.estimation;

import java.util.Objects;

import model.trip.RequestId;


/*
 Estimates how much serving a customer is worth for the taxi, used by customer selection.
 */
public record TripEstimate(
        RequestId requestId,
        long fareCents, //What the customer pays(considers only the distance the customer is on board)
        double serviceTimeSeconds, //The duration the taxi is busy(including pickup)
        double totalDistanceMeters,
        double paidDistanceMeters,
        double emptyDistanceMeters
) {
    public TripEstimate {
        Objects.requireNonNull(requestId);
    }
}
