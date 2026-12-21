package model.demand;

import model.request.RequestId;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public record DemandSchedule(
        List<ScheduledRequest> requests
) {

    public DemandSchedule {

        requests = List.copyOf(requests);

        Set<RequestId> requestIds = new HashSet<>();

        for (ScheduledRequest scheduledRequest : requests) {

            RequestId requestId =
                    scheduledRequest.request().requestId();

            if (!requestIds.add(requestId)) {

                throw new IllegalArgumentException(
                        "Duplicate request ID: " + requestId
                );
            }
        }

        requests = requests.stream()
                .sorted(
                        Comparator.comparingDouble(
                                ScheduledRequest::releaseTimeSeconds
                        )
                )
                .toList();
    }
}