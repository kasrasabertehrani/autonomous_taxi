package model.trip.demand;

import model.trip.RequestId;
import model.trip.TripRequest;
import model.demand.DemandSchedule;
import model.demand.ScheduledRequest;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DemandScheduleTest {

    private static final long A = 101L;
    private static final long B = 102L;

    private ScheduledRequest createScheduledRequest(
            String requestId,
            double releaseTimeSeconds
    ) {

        TripRequest request = TripRequest.direct(
                new RequestId(requestId),
                A,
                B
        );

        return new ScheduledRequest(
                releaseTimeSeconds,
                request
        );
    }

    @Test
    void shouldCreateEmptyDemandSchedule() {

        // Act
        DemandSchedule schedule =
                new DemandSchedule(List.of());

        // Assert
        assertTrue(schedule.requests().isEmpty());
    }

    @Test
    void shouldMaintainRequestsInChronologicalOrder() {

        // Arrange
        ScheduledRequest first =
                createScheduledRequest("request-1", 10.0);

        ScheduledRequest second =
                createScheduledRequest("request-2", 30.0);

        ScheduledRequest third =
                createScheduledRequest("request-3", 60.0);

        // Act
        DemandSchedule schedule = new DemandSchedule(
                List.of(third, first, second)
        );

        // Assert
        assertEquals(
                List.of(first, second, third),
                schedule.requests()
        );
    }

    @Test
    void shouldPreserveRelativeOrderForEqualReleaseTimes() {

        // Arrange
        ScheduledRequest first =
                createScheduledRequest("request-1", 30.0);

        ScheduledRequest second =
                createScheduledRequest("request-2", 30.0);

        ScheduledRequest third =
                createScheduledRequest("request-3", 30.0);

        // Act
        DemandSchedule schedule = new DemandSchedule(
                List.of(second, third, first)
        );

        // Assert
        assertEquals(
                List.of(second, third, first),
                schedule.requests()
        );
    }

    @Test
    void shouldRejectDuplicateRequestIds() {

        // Arrange
        ScheduledRequest first =
                createScheduledRequest("request-1", 10.0);

        ScheduledRequest second =
                createScheduledRequest("request-1", 30.0);

        // Act & Assert
        assertThrows(
                IllegalArgumentException.class,
                () -> new DemandSchedule(
                        List.of(first, second)
                )
        );
    }

    @Test
    void shouldRejectNullRequestList() {

        assertThrows(
                NullPointerException.class,
                () -> new DemandSchedule(null)
        );
    }

    @Test
    void shouldRejectNullScheduledRequest() {

        // Arrange
        ScheduledRequest first =
                createScheduledRequest("request-1", 10.0);

        List<ScheduledRequest> requests =
                Arrays.asList(first, null);

        // Act & Assert
        assertThrows(
                NullPointerException.class,
                () -> new DemandSchedule(requests)
        );
    }

    @Test
    void shouldDefensivelyCopyScheduledRequests() {

        // Arrange
        ScheduledRequest first =
                createScheduledRequest("request-1", 10.0);

        List<ScheduledRequest> requests =
                new ArrayList<>(List.of(first));

        DemandSchedule schedule =
                new DemandSchedule(requests);

        // Act
        requests.clear();

        // Assert
        assertEquals(
                List.of(first),
                schedule.requests()
        );
    }

    @Test
    void shouldExposeImmutableScheduledRequests() {

        // Arrange
        ScheduledRequest first =
                createScheduledRequest("request-1", 10.0);

        DemandSchedule schedule =
                new DemandSchedule(List.of(first));

        // Act & Assert
        assertThrows(
                UnsupportedOperationException.class,
                () -> schedule.requests().clear()
        );
    }
}