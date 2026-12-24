package model.trip.demand;

import model.trip.RequestId;
import model.trip.TripRequest;
import model.demand.ScheduledRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class ScheduledRequestTest {

    private static final long A = 101L;
    private static final long B = 102L;

    private static final TripRequest REQUEST =
            TripRequest.direct(
                    new RequestId("request-1"),
                    A,
                    B
            );

    @Test
    void shouldCreateScheduledRequest() {

        // Act
        ScheduledRequest scheduledRequest =
                new ScheduledRequest(
                        30.0,
                        REQUEST
                );

        // Assert
        assertEquals(
                30.0,
                scheduledRequest.releaseTimeSeconds()
        );

        assertEquals(
                REQUEST,
                scheduledRequest.request()
        );
    }

    @Test
    void shouldAllowRequestAtSimulationStart() {

        // Act
        ScheduledRequest scheduledRequest =
                new ScheduledRequest(
                        0.0,
                        REQUEST
                );

        // Assert
        assertEquals(
                0.0,
                scheduledRequest.releaseTimeSeconds()
        );

        assertEquals(
                REQUEST,
                scheduledRequest.request()
        );
    }

    @Test
    void shouldRejectNullRequest() {

        assertThrows(
                NullPointerException.class,
                () -> new ScheduledRequest(
                        30.0,
                        null
                )
        );
    }

    @ParameterizedTest
    @ValueSource(doubles = {
            -1.0,
            -0.1,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY
    })
    void shouldRejectInvalidReleaseTime(
            double releaseTimeSeconds
    ) {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ScheduledRequest(
                        releaseTimeSeconds,
                        REQUEST
                )
        );
    }
}