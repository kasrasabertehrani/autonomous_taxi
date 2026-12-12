package controller;

import model.request.CancellationRequest;
import model.request.RequestId;
import model.taxi.Taxi;

import java.util.Optional;
import java.util.random.RandomGenerator;

public class CancellationRequestGenerator {

    private final Taxi taxi;
    private final RandomGenerator random;

    private RequestId lastEvaluatedRequestId;

    public CancellationRequestGenerator(
            Taxi taxi,
            RandomGenerator random
    ) {
        this.taxi = taxi;
        this.random = random;
    }

    public Optional<CancellationRequest> generate() {

        return taxi.getCurrentRequest()
                .flatMap(request -> {

                    RequestId id = request.requestId();

                    if (id.equals(lastEvaluatedRequestId)) {
                        return Optional.empty();
                    }

                    lastEvaluatedRequestId = id;

                    if (random.nextDouble() > 0.7) {
                        return Optional.of(
                                new CancellationRequest(id)
                        );
                    }

                    return Optional.empty();
                });
    }

}
