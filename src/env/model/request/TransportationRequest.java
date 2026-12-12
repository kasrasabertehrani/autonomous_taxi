package model.request;

import jason.environment.grid.Location;

import java.util.Objects;

public record TransportationRequest(RequestId requestId, Location pickup, Location destination) {

    public TransportationRequest{
        Objects.requireNonNull(requestId);
        Objects.requireNonNull(pickup);
        Objects.requireNonNull(destination);

    }
}
