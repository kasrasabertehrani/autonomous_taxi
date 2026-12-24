package model.demand;

import model.trip.TripRequest;

import java.util.Objects;

public record ScheduledRequest(
        double releaseTimeSeconds,
        TripRequest request
) {

    public ScheduledRequest {

        Objects.requireNonNull(request);

        if (!Double.isFinite(releaseTimeSeconds)
                || releaseTimeSeconds < 0.0) {

            throw new IllegalArgumentException(
                    "Release time must be finite and non-negative"
            );
        }
    }
}