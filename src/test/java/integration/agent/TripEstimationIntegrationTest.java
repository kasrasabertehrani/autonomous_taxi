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
}
