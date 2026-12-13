package model.taxi;

import model.request.GeographicalTransportationRequest;

import java.util.Optional;

public record TaxiTransportationSnapshot(
        TaxiStatus status,
        Optional<GeographicalTransportationRequest> currentRequest
) {
}