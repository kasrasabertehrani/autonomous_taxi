package model.request;



import java.util.Objects;

public record GeographicalTransportationRequest(
        RequestId requestId,
        long pickupNodeId,
        long destinationNodeId
)  {

    public GeographicalTransportationRequest {
        Objects.requireNonNull(requestId);
    }
}
