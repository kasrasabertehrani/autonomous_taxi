package model.taxi;



import model.request.TaxiRequest;

import java.util.Optional;

public record TaxiTransportationSnapshot(
        TaxiStatus status,
        Optional<TaxiRequest> currentRequest
) {
}
