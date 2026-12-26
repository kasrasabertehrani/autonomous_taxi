package integration.agent;

import integration.support.JasonIntegrationFixture;
import integration.support.JasonTestRunner;

import infra.bootstrap.SimulationBootstrap;
import infra.bootstrap.SimulationRuntime;

import jason.asSyntax.ASSyntax;
import jason.infra.local.LocalAgArch;

import model.trip.RequestId;
import model.trip.TripRequest;

import org.junit.jupiter.api.Test;

import jason.asSemantics.Message;
import jason.asSyntax.Literal;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

import static integration.support.SimulationTestDefaults.DEFAULT_FARE_POLICY;
import static integration.support.SimulationTestDefaults.DEFAULT_TIMER_DEADLINE;
import static integration.support.SimulationTestDefaults.EMPTY_DEMAND_PROVIDER;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
 It runs with trip estimation mode switched on, this way the environment sends a request_estimate
 after each request. The exact numbers are checked by the unit tests.
 */
class TripEstimationIntegrationTest
        extends JasonIntegrationFixture {

    @Test
    void agentReceivesAnEstimateForEachRequest()
            throws Exception {

        try (SimulationRuntime runtime = new SimulationBootstrap()
                     .withTripEstimation()
                     .initialize(
                             "/filtered_map.osm",
                             A,
                             TAXI_SPEED,
                             50,
                             DEFAULT_TIMER_DEADLINE,
                             DEFAULT_FARE_POLICY,
                             EMPTY_DEMAND_PROVIDER
                     );
             JasonTestRunner runner = createRunner(runtime)) {

            // starts the agent and waits until it reaches A
            LocalAgArch taxi = startNavigationAgent(runner);

            // submits request from B to C.
            assertTrue(
                    runtime.requestService().processRequest(
                            TripRequest.direct(new RequestId("request-1"), B, C)
                    )
            );

            // doesn't consider the value for estimates, only waits until an estimate has arrived for request-1
            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "request_estimate(\"request-1\", _, _)"
                                    )
                            )
                    );
        }
    }
    @Test
    void shouldSelectBestCustomerUsingAutomaticallyGeneratedEstimates()
            throws Exception {

        double timerDeadline = 10.0;

        // Arrange
        try (SimulationRuntime runtime =
                     new SimulationBootstrap()
                             .withTripEstimation()
                             .initialize(
                                     "/filtered_map.osm",
                                     A,
                                     TAXI_SPEED,
                                     50,
                                     timerDeadline,
                                     DEFAULT_FARE_POLICY,
                                     EMPTY_DEMAND_PROVIDER
                             );

             JasonTestRunner runner = createRunner(runtime)) {

            LocalAgArch taxi = startNavigationAgent(runner);

            // Configure the strategy, not the estimates

            Literal strategy = ASSyntax.parseLiteral(
                    "selection_strategy(revenue_maximization)"
            );

            taxi.receiveMsg(
                    new Message(
                            "tell",
                            "test_driver",
                            "taxi",
                            strategy
                    )
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(taxi, strategy)
                                    && agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "collection_state(ready)"
                                    )
                            )
                                    && agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "taxi_state(available)"
                                    )
                            )
                    );

            // Verify geographical assumptions

            assertEquals(
                    List.of(A, B),
                    runtime.aStar().findPath(A, B)
            );

            assertEquals(
                    List.of(B, C),
                    runtime.aStar().findPath(B, C)
            );

            double distanceAB = runtime.roadNetwork()
                    .findEdge(A, B)
                    .orElseThrow()
                    .cost();

            double distanceBC = runtime.roadNetwork()
                    .findEdge(B, C)
                    .orElseThrow()
                    .cost();

            // First customer requires an empty approach journey

            TripRequest firstRequest = TripRequest.direct(
                    new RequestId("request-1"),
                    B,
                    C
            );

            long firstFare =
                    DEFAULT_FARE_POLICY.calculateFare(distanceBC);

            double firstServiceTime =
                    distanceAB / TAXI_SPEED
                            + distanceBC / TAXI_SPEED;

            // Second customer is already at the taxi's location

            TripRequest secondRequest = TripRequest.direct(
                    new RequestId("request-2"),
                    A,
                    B
            );

            long secondFare =
                    DEFAULT_FARE_POLICY.calculateFare(distanceAB);

            double secondServiceTime =
                    distanceAB / TAXI_SPEED;

            // Verify that the second request is more profitable

            assertTrue(
                    secondFare / secondServiceTime
                            > firstFare / firstServiceTime
            );

            Literal firstEstimate = ASSyntax.createLiteral(
                    "request_estimate",
                    ASSyntax.createString("request-1"),
                    ASSyntax.createNumber(firstFare),
                    ASSyntax.createNumber(firstServiceTime)
            );

            Literal secondEstimate = ASSyntax.createLiteral(
                    "request_estimate",
                    ASSyntax.createString("request-2"),
                    ASSyntax.createNumber(secondFare),
                    ASSyntax.createNumber(secondServiceTime)
            );

            // Act: submit the first request

            assertTrue(
                    runtime.requestService()
                            .processRequest(firstRequest)
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            runtime.timerService().isRunning()
                                    && agentBelieves(taxi, firstEstimate)
                    );

            // Submit the competing request

            assertTrue(
                    runtime.requestService()
                            .processRequest(secondRequest)
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(taxi, firstEstimate)
                                    && agentBelieves(
                                    taxi,
                                    secondEstimate
                            )
                    );

            // No customer may be accepted before the deadline

            runtime.clock().tick(9.0);

            assertTrue(runtime.timerService().isRunning());
            assertTrue(runtime.taxi().isAvailable());
            assertFalse(runtime.taxi().isMoving());

            assertTrue(
                    runtime.taxi().getCurrentRequest().isEmpty()
            );

            // Expire the collection window

            runtime.clock().tick(1.0);

            // Verify autonomous selection and execution

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            runtime.taxi()
                                    .getCurrentRequest()
                                    .equals(Optional.of(secondRequest))
                                    && runtime.taxi().hasPassenger()
                                    && runtime.taxi().isMoving()
                    );

            assertTrue(runtime.timerService().isCompleted());

            assertTrue(
                    agentBelieves(
                            taxi,
                            ASSyntax.parseLiteral(
                                    "selected_customer(\"request-2\")"
                            )
                    )
            );

            // Complete the selected customer's journey

            runtime.clock().tick(secondServiceTime * 1.01);

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            runtime.taxi()
                                    .getLastCompletedRequestId()
                                    .equals(
                                            Optional.of(
                                                    secondRequest.requestId()
                                            )
                                    )
                                    && runtime.timerService().isReady()
                    );

            // Assert final transportation state

            assertEquals(B, runtime.taxi().getCurrentNode());
            assertTrue(runtime.taxi().isAvailable());
            assertFalse(runtime.taxi().isMoving());
            assertFalse(runtime.taxi().hasPassenger());

            // Estimated fare and actual settled fare agree

            assertEquals(
                    secondFare,
                    runtime.taxi().getEarnedIncomeCents()
            );

            // Verify collection reset

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "collection_state(ready)"
                                    )
                            )
                                    && !agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "request_estimate(_, _, _)"
                                    )
                            )
                                    && !agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "request_transportation(_, _, _)"
                                    )
                            )
                    );
        }
    }
}
