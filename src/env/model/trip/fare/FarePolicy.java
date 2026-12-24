package model.trip.fare;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record FarePolicy(
        long baseFareCents,
        long farePerKilometerCents
) {

    public FarePolicy {

        if (baseFareCents < 0) {

            throw new IllegalArgumentException(
                    "Base fare must not be negative"
            );
        }

        if (farePerKilometerCents < 0) {

            throw new IllegalArgumentException(
                    "Fare per kilometer must not be negative"
            );
        }
    }

    public long calculateFare(
            double passengerDistanceMeters
    ) {

        if (!Double.isFinite(passengerDistanceMeters)
                || passengerDistanceMeters < 0.0) {

            throw new IllegalArgumentException(
                    "Passenger distance must be finite and non-negative"
            );
        }

        BigDecimal distanceFare = BigDecimal
                .valueOf(passengerDistanceMeters)
                .multiply(
                        BigDecimal.valueOf(farePerKilometerCents)
                )
                .movePointLeft(3);

        return BigDecimal.valueOf(baseFareCents)
                .add(distanceFare)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
    }
}