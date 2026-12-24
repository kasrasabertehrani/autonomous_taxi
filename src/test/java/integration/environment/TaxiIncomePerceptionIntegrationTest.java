package integration.environment;

import infra.controller.GeographicalTaxiEnvironment;
import integration.support.JasonIntegrationFixture;

import infra.bootstrap.SimulationBootstrap;
import infra.bootstrap.SimulationRuntime;

import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.infra.local.LocalAgArch;

import model.network.Route;
import model.network.RouteSegment;
import model.demand.DemandSchedule;
import model.taxi.Taxi;
import model.trip.RequestId;
import model.trip.TripRequest;
import model.trip.fare.FarePolicy;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

class TaxiIncomePerceptionIntegrationTest
        extends JasonIntegrationFixture {

    private static final String CONFIG =
            "src/test/resources/customer_selection_test.mas2j";

    @Test
    void shouldExposeInitialIncomePercept()
            throws Exception {

        try (SimulationRuntime runtime =
                     createIncomeRuntime()) {

            GeographicalTaxiEnvironment environment =
                    new GeographicalTaxiEnvironment(runtime);

            // Assert
            assertIncomePercept(environment, 0L);
        }
    }

    @Test
    void shouldNotExposeIncomeBeforeSuccessfulDropOff()
            throws Exception {

        try (SimulationRuntime runtime =
                     createIncomeRuntime()) {

            GeographicalTaxiEnvironment environment =
                    new GeographicalTaxiEnvironment(runtime);

            Taxi taxi = runtime.taxi();

            // Arrange
            acceptAndPickup(
                    taxi,
                    environment,
                    "request-1",
                    A,
                    B
            );

            assertTrue(taxi.startRoute(
                    new Route(List.of(
                            new RouteSegment(A, B, 1000.0)
                    ))
            ));

            // Advance halfway through the journey

            assertFalse(taxi.advanceMovement(50.0));

            assertIncomePercept(environment, 0L);

            // Attempt premature drop-off

            assertFalse(environment.executeAction(
                    "taxi",
                    ASSyntax.createStructure("dropoff")
            ));

            assertIncomePercept(environment, 0L);

            // Arrive at destination

            assertTrue(taxi.advanceMovement(50.0));

            assertIncomePercept(environment, 0L);

            // Successfully complete the journey

            assertTrue(environment.executeAction(
                    "taxi",
                    ASSyntax.createStructure("dropoff")
            ));

            assertIncomePercept(environment, 350L);
        }
    }

    @Test
    void shouldExposeAccumulatedIncomeAcrossConsecutiveJourneys()
            throws Exception {

        try (SimulationRuntime runtime =
                     createIncomeRuntime()) {

            GeographicalTaxiEnvironment environment =
                    new GeographicalTaxiEnvironment(runtime);

            Taxi taxi = runtime.taxi();

            // First journey: 1000 metres

            completeJourney(
                    taxi,
                    environment,
                    "request-1",
                    A,
                    B,
                    1000.0
            );

            assertIncomePercept(environment, 350L);

            // Second journey: 2000 metres

            completeJourney(
                    taxi,
                    environment,
                    "request-2",
                    B,
                    C,
                    2000.0
            );

            assertIncomePercept(environment, 850L);
        }
    }

    @Test
    void shouldNotExposeIncomeToOtherAgents()
            throws Exception {

        try (SimulationRuntime runtime =
                     createIncomeRuntime()) {

            GeographicalTaxiEnvironment environment =
                    new GeographicalTaxiEnvironment(runtime);

            assertTrue(
                    environment.getPercepts("other_agent")
                            .stream()
                            .noneMatch(percept ->
                                    percept.getFunctor()
                                            .equals("earned_income")
                            )
            );
        }
    }

    @Test
    void shouldUpdateAgentIncomeBeliefAfterEachCompletedJourney()
            throws Exception {

        try (SimulationRuntime runtime =
                     createIncomeRuntime();

             var runner = createRunner(runtime)) {

            // Arrange

            GeographicalTaxiEnvironment environment =
                    new GeographicalTaxiEnvironment(runtime);

            LocalAgArch agent =
                    startAgent(runner, CONFIG);

            Taxi taxi = runtime.taxi();

            Literal initialIncome = ASSyntax.parseLiteral(
                    "earned_income(0)[source(percept)]"
            );

            Literal incomeAfterFirstJourney =
                    ASSyntax.parseLiteral(
                            "earned_income(350)[source(percept)]"
                    );

            Literal incomeAfterSecondJourney =
                    ASSyntax.parseLiteral(
                            "earned_income(850)[source(percept)]"
                    );

            // Verify initial belief

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(agent, initialIncome)
                    );

            // First journey

            completeJourney(
                    taxi,
                    environment,
                    "request-1",
                    A,
                    B,
                    1000.0
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(
                                    agent,
                                    incomeAfterFirstJourney
                            )
                                    && !agentBelieves(
                                    agent,
                                    initialIncome
                            )
                    );

            // Second journey

            completeJourney(
                    taxi,
                    environment,
                    "request-2",
                    B,
                    C,
                    2000.0
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(
                                    agent,
                                    incomeAfterSecondJourney
                            )
                                    && !agentBelieves(
                                    agent,
                                    incomeAfterFirstJourney
                            )
                                    && !agentBelieves(
                                    agent,
                                    initialIncome
                            )
                    );
        }
    }


    // Runtime helper

    private SimulationRuntime createIncomeRuntime()
            throws Exception {

        return new SimulationBootstrap().initialize(
                "/filtered_map.osm",
                A,
                TAXI_SPEED,
                100L,
                15.0,
                new FarePolicy(200L, 150L),
                () -> new DemandSchedule(List.of())
        );
    }


    // Perception helper

    private void assertIncomePercept(
            GeographicalTaxiEnvironment environment,
            long expectedIncome
    ) {

        List<Literal> incomePercepts =
                environment.getPercepts("taxi")
                        .stream()
                        .filter(percept ->
                                percept.getFunctor()
                                        .equals("earned_income")
                        )
                        .toList();

        Literal expected = ASSyntax.createLiteral(
                "earned_income",
                ASSyntax.createNumber(expectedIncome)
        );

        assertEquals(
                List.of(expected),
                incomePercepts
        );
    }


    // Transportation helpers

    private void acceptAndPickup(
            Taxi taxi,
            GeographicalTaxiEnvironment environment,
            String requestId,
            long pickup,
            long destination
    ) {

        TripRequest request = TripRequest.direct(
                new RequestId(requestId),
                pickup,
                destination
        );

        assertTrue(taxi.acceptRequest(request));

        assertTrue(environment.executeAction(
                "taxi",
                ASSyntax.createStructure("pickup")
        ));
    }

    private void completeJourney(
            Taxi taxi,
            GeographicalTaxiEnvironment environment,
            String requestId,
            long pickup,
            long destination,
            double distance
    ) {

        acceptAndPickup(
                taxi,
                environment,
                requestId,
                pickup,
                destination
        );

        assertTrue(taxi.startRoute(
                new Route(List.of(
                        new RouteSegment(
                                pickup,
                                destination,
                                distance
                        )
                ))
        ));

        assertTrue(
                taxi.advanceMovement(distance / TAXI_SPEED)
        );

        assertTrue(environment.executeAction(
                "taxi",
                ASSyntax.createStructure("dropoff")
        ));
    }
}