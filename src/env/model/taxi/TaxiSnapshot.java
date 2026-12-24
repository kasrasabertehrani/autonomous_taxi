package model.taxi;


public record TaxiSnapshot(
        TaxiPositionSnapshot position,
        TaxiTransportationSnapshot transportation,
        long earnedIncomeCents
) {
}
