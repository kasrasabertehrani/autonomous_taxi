package model.taxi;

import model.trip.TripRequest;

import java.util.Optional;

public record TaxiTransportationSnapshot(
        TaxiStatus status,
        Optional<TripRequest> currentRequest
) {
}