package model.request;


import java.util.Objects;

public record CancellationRequest(RequestId requestId) {

    public CancellationRequest {
        Objects.requireNonNull(requestId);
    }
}
