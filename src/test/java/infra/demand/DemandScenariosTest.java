package infra.demand;

import model.demand.DemandSchedule;
import model.demand.ScheduledRequest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class DemandScenariosTest {

    private static Stream<Arguments> scenarios() {

        return Stream.of(

                Arguments.of(
                        "Basic transportation",
                        DemandScenarios.basicTransportation(),
                        List.of(5.0)
                ),

                Arguments.of(
                        "Simultaneous requests",
                        DemandScenarios.simultaneousRequests(),
                        List.of(5.0, 5.0, 5.0)
                ),

                Arguments.of(
                        "Time-based collection",
                        DemandScenarios.timeBasedCollection(),
                        List.of(5.0, 12.0)
                ),

                Arguments.of(
                        "Count-based collection",
                        DemandScenarios.countBasedCollection(),
                        List.of(5.0, 8.0, 11.0)
                ),

                Arguments.of(
                        "Requests while busy",
                        DemandScenarios.requestsWhileBusy(),
                        List.of(5.0, 40.0, 80.0, 300.0)
                ),

                Arguments.of(
                        "Infeasible requests",
                        DemandScenarios.infeasibleRequests(),
                        List.of(5.0, 7.0, 9.0, 11.0)
                ),

                Arguments.of(
                        "Consecutive customers",
                        DemandScenarios.consecutiveCustomers(),
                        List.of(5.0, 120.0, 300.0, 600.0)
                ),

                Arguments.of(
                        "No demand",
                        DemandScenarios.noDemand(),
                        List.of()
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("scenarios")
    void shouldProvideValidDemandSchedule(
            String scenarioName,
            List<ScheduledRequest> requests,
            List<Double> expectedReleaseTimes
    ) {

        // Act
        DemandSchedule schedule = assertDoesNotThrow(
                () -> new DemandSchedule(requests)
        );

        // Assert
        assertEquals(
                expectedReleaseTimes,
                schedule.requests()
                        .stream()
                        .map(ScheduledRequest::releaseTimeSeconds)
                        .toList()
        );

        assertTrue(
                schedule.requests()
                        .stream()
                        .allMatch(scheduledRequest ->
                                scheduledRequest.request()
                                        .stops()
                                        .isEmpty()
                        )
        );
    }
}