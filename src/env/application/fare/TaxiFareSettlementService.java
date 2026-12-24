package application.fare;

import model.taxi.Taxi;
import model.trip.fare.FarePolicy;

import java.util.Objects;

public final class TaxiFareSettlementService {

    private final Taxi taxi;
    private final FarePolicy farePolicy;

    public TaxiFareSettlementService(
            Taxi taxi,
            FarePolicy farePolicy
    ) {

        this.taxi = Objects.requireNonNull(taxi);
        this.farePolicy = Objects.requireNonNull(farePolicy);
    }

    public boolean dropOff() {

        synchronized (taxi) {

            double passengerDistance =
                    taxi.getPassengerDistanceTravelled();

            long fareCents =
                    farePolicy.calculateFare(passengerDistance);

            return taxi.dropOff(fareCents);
        }
    }
}