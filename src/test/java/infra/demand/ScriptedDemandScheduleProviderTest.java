package infra.demand;



import application.demand.DemandScheduleProvider;
import model.demand.DemandSchedule;
import model.demand.ScheduledRequest;
import model.request.RequestId;
import model.trip.TripRequest;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ScriptedDemandScheduleProviderTest {

    private static final long A = 101L;
    private static final long B = 102L;
    private static final long C = 103L;
    private static final long D = 104L;

    private static final ScheduledRequest FIRST_REQUEST =
            new ScheduledRequest(
                    10.0,
                    TripRequest.direct(
                            new RequestId("request-1"),
                            A,
                            B
                    )
            );

    private static final ScheduledRequest SECOND_REQUEST =
            new ScheduledRequest(
                    30.0,
                    TripRequest.direct(
                            new RequestId("request-2"),
                            B,
                            C
                    )
            );

    @Test
    void shouldLoadSuppliedDemandSchedule() {

        // Arrange
        DemandScheduleProvider provider =
                new ScriptedDemandScheduleProvider(
                        List.of(
                                FIRST_REQUEST,
                                SECOND_REQUEST
                        )
                );

        // Act
        DemandSchedule schedule = provider.load();

        // Assert
        assertEquals(
                new DemandSchedule(
                        List.of(
                                FIRST_REQUEST,
                                SECOND_REQUEST
                        )
                ),
                schedule
        );
    }

    @Test
    void shouldReturnEquivalentScheduleOnRepeatedLoads() {

        // Arrange
        DemandScheduleProvider provider =
                new ScriptedDemandScheduleProvider(
                        List.of(
                                FIRST_REQUEST,
                                SECOND_REQUEST
                        )
                );

        // Act
        DemandSchedule firstSchedule = provider.load();
        DemandSchedule secondSchedule = provider.load();

        // Assert
        assertEquals(firstSchedule, secondSchedule);
    }

    @Test
    void shouldSupportEmptyDemandSchedule() {

        // Arrange
        DemandScheduleProvider provider =
                new ScriptedDemandScheduleProvider(
                        List.of()
                );

        // Act
        DemandSchedule schedule = provider.load();

        // Assert
        assertTrue(schedule.requests().isEmpty());
    }

    @Test
    void shouldSupportMultiStopRequests() {

        // Arrange
        TripRequest tripRequest = TripRequest.ordered(
                new RequestId("request-3"),
                A,
                D,
                List.of(B, C)
        );

        ScheduledRequest scheduledRequest =
                new ScheduledRequest(
                        20.0,
                        tripRequest
                );

        DemandScheduleProvider provider =
                new ScriptedDemandScheduleProvider(
                        List.of(
                                FIRST_REQUEST,
                                scheduledRequest
                        )
                );

        // Act
        DemandSchedule schedule = provider.load();

        // Assert
        assertEquals(
                List.of(
                        FIRST_REQUEST,
                        scheduledRequest
                ),
                schedule.requests()
        );
    }

    @Test
    void shouldNotBeAffectedByChangesToSuppliedRequests() {

        // Arrange
        List<ScheduledRequest> requests =
                new ArrayList<>(
                        List.of(FIRST_REQUEST)
                );

        DemandScheduleProvider provider =
                new ScriptedDemandScheduleProvider(
                        requests
                );

        // Act
        requests.add(SECOND_REQUEST);

        DemandSchedule schedule = provider.load();

        // Assert
        assertEquals(
                List.of(FIRST_REQUEST),
                schedule.requests()
        );
    }
}
