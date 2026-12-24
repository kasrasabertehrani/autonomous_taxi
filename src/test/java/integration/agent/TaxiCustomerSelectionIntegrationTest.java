package integration.agent;

import integration.support.JasonIntegrationFixture;
import integration.support.JasonTestRunner;

import infra.bootstrap.SimulationBootstrap;
import infra.bootstrap.SimulationRuntime;

import jason.asSemantics.Message;
import jason.asSyntax.ASSyntax;
import jason.infra.local.LocalAgArch;

import model.trip.RequestId;
import model.trip.TripRequest;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static integration.support.SimulationTestDefaults.DEFAULT_FARE_POLICY;
import static integration.support.SimulationTestDefaults.EMPTY_DEMAND_PROVIDER;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

class TaxiCustomerSelectionIntegrationTest
        extends JasonIntegrationFixture {

    private static final double TIMER_DEADLINE = 10.0;

    @Test
    void shouldAcceptBestCustomerOnlyAfterCollectionDeadline()
            throws Exception {

        // Arrange
        try (SimulationRuntime runtime = createSelectionRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            LocalAgArch taxi = startAgent(runner, TAXI_CONFIG);

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(
                                    taxi,
                                    ASSyntax.createLiteral(
                                            "position",
                                            ASSyntax.createNumber(A)
                                    )
                            )
                                    && agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "taxi_state(available)"
                                    )
                            )
                    );

            TripRequest firstRequest = TripRequest.direct(
                    new RequestId("request-1"),
                    B,
                    C
            );

            TripRequest secondRequest = TripRequest.direct(
                    new RequestId("request-2"),
                    C,
                    B
            );

            sendBelief(
                    taxi,
                    "selection_strategy(revenue_maximization)"
            );

            sendBelief(
                    taxi,
                    "request_estimate(\"request-1\", 600, 120)"
            );

            sendBelief(
                    taxi,
                    "request_estimate(\"request-2\", 1000, 100)"
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "selection_strategy(revenue_maximization)"
                                    )
                            )
                                    && agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "request_estimate(\"request-1\", 600, 120)"
                                    )
                            )
                                    && agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "request_estimate(\"request-2\", 1000, 100)"
                                    )
                            )
                    );

            // Act: submit the first customer
            assertTrue(
                    runtime.requestService()
                            .processRequest(firstRequest)
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            runtime.timerService().isRunning()
                    );

            // Taxi must remain available during collection
            assertTrue(runtime.taxi().isAvailable());
            assertFalse(runtime.taxi().isMoving());
            assertTrue(
                    runtime.taxi().getCurrentRequest().isEmpty()
            );

            // Submit another customer
            assertTrue(
                    runtime.requestService()
                            .processRequest(secondRequest)
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(
                                    taxi,
                                    ASSyntax.createLiteral(
                                            "request_transportation",
                                            ASSyntax.createString("request-2"),
                                            ASSyntax.createNumber(C),
                                            ASSyntax.createNumber(B)
                                    )
                            )
                    );

            // Advance time without reaching the deadline
            runtime.clock().tick(9.0);

            assertTrue(runtime.timerService().isRunning());
            assertTrue(runtime.taxi().isAvailable());
            assertFalse(runtime.taxi().isMoving());
            assertTrue(
                    runtime.taxi().getCurrentRequest().isEmpty()
            );

            // Reach the collection deadline
            runtime.clock().tick(1.0);

            // Assert: the taxi must select and accept
            // the customer with the higher revenue rate
            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            runtime.taxi()
                                    .getCurrentRequest()
                                    .equals(Optional.of(secondRequest))
                    );

            assertFalse(runtime.taxi().isAvailable());
            assertTrue(runtime.timerService().isCompleted());

            assertTrue(
                    agentBelieves(
                            taxi,
                            ASSyntax.parseLiteral(
                                    "selected_customer(\"request-2\")"
                            )
                    )
            );
        }
    }

    private SimulationRuntime createSelectionRuntime()
            throws Exception {

        return new SimulationBootstrap().initialize(
                "/filtered_map.osm",
                A,
                TAXI_SPEED,
                50,
                TIMER_DEADLINE,
                DEFAULT_FARE_POLICY,
                EMPTY_DEMAND_PROVIDER
        );
    }
    @Test
    void shouldResetCollectionAfterCompletingSelectedRequest()
            throws Exception {

        // Arrange
        try (SimulationRuntime runtime = createSelectionRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            LocalAgArch taxi = startAgent(runner, TAXI_CONFIG);

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(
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

            TripRequest selectedRequest = TripRequest.direct(
                    new RequestId("request-1"),
                    A,
                    B
            );

            TripRequest otherRequest = TripRequest.direct(
                    new RequestId("request-2"),
                    B,
                    C
            );

            sendBelief(
                    taxi,
                    "selection_strategy(revenue_maximization)"
            );

            sendBelief(
                    taxi,
                    "request_estimate(\"request-1\", 1000, 100)"
            );

            sendBelief(
                    taxi,
                    "request_estimate(\"request-2\", 600, 120)"
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "selection_strategy(revenue_maximization)"
                                    )
                            )
                                    && agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "request_estimate(\"request-1\", 1000, 100)"
                                    )
                            )
                                    && agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "request_estimate(\"request-2\", 600, 120)"
                                    )
                            )
                    );

            // Submit transportation requests

            assertTrue(
                    runtime.requestService()
                            .processRequest(selectedRequest)
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            runtime.timerService().isRunning()
                    );

            assertTrue(
                    runtime.requestService()
                            .processRequest(otherRequest)
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "request_transportation(\"request-1\", _, _)"
                                    )
                            )
                                    && agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "request_transportation(\"request-2\", _, _)"
                                    )
                            )
                    );

            // Act: complete the collection window

            runtime.clock().tick(TIMER_DEADLINE);

            // Taxi is already at the selected pickup location

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            runtime.taxi()
                                    .getCurrentRequest()
                                    .equals(Optional.of(selectedRequest))
                                    && runtime.taxi().hasPassenger()
                                    && runtime.taxi().isMoving()
                    );

            // Collection must remain completed during transportation

            assertTrue(runtime.timerService().isCompleted());
            assertFalse(runtime.taxi().isAvailable());

            // Complete the short geographical route

            runtime.clock().tick(3600.0);

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            runtime.taxi()
                                    .getLastCompletedRequestId()
                                    .equals(
                                            Optional.of(
                                                    selectedRequest.requestId()
                                            )
                                    )
                    );

            // Assert: transportation completed successfully

            assertEquals(B, runtime.taxi().getCurrentNode());
            assertTrue(runtime.taxi().isAvailable());
            assertFalse(runtime.taxi().isMoving());
            assertFalse(runtime.taxi().hasPassenger());

            assertTrue(
                    runtime.taxi().getCurrentRequest().isEmpty()
            );

            // Assert: collection lifecycle has been reset

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            runtime.timerService().isReady()
                                    && agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "collection_state(ready)"
                                    )
                            )
                                    && !agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "request_transportation(_, _, _)"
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
                                            "collection_completed(_)"
                                    )
                            )
                                    && !agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "selected_customer(_)"
                                    )
                            )
                    );

            // Selection strategy must survive the reset

            assertTrue(
                    agentBelieves(
                            taxi,
                            ASSyntax.parseLiteral(
                                    "selection_strategy(revenue_maximization)"
                            )
                    )
            );
        }
    }
    @Test
    void shouldResetCollectionWhenNoEligibleCustomerExists()
            throws Exception {

        // Arrange
        try (SimulationRuntime runtime = createSelectionRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            LocalAgArch taxi = startAgent(runner, TAXI_CONFIG);

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(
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

            TripRequest request = TripRequest.direct(
                    new RequestId("request-1"),
                    B,
                    C
            );

            sendBelief(
                    taxi,
                    "selection_strategy(revenue_maximization)"
            );

            // Provide an invalid fare estimation
            sendBelief(
                    taxi,
                    "request_estimate(\"request-1\", 0, 100)"
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "selection_strategy(revenue_maximization)"
                                    )
                            )
                                    && agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "request_estimate(\"request-1\", 0, 100)"
                                    )
                            )
                    );

            assertTrue(
                    runtime.requestService()
                            .processRequest(request)
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            runtime.timerService().isRunning()
                                    && agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "collection_state(collecting)"
                                    )
                            )
                                    && agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "request_transportation(\"request-1\", _, _)"
                                    )
                            )
                    );

            // Act
            runtime.clock().tick(TIMER_DEADLINE);

            // Assert: collection must be reset

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            runtime.timerService().isReady()
                                    && agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "collection_state(ready)"
                                    )
                            )
                                    && !agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "request_transportation(_, _, _)"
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
                                            "collection_completed(_)"
                                    )
                            )
                                    && !agentBelieves(
                                    taxi,
                                    ASSyntax.parseLiteral(
                                            "no_customer_selected"
                                    )
                            )
                    );

            // Taxi must remain unaffected

            assertEquals(A, runtime.taxi().getCurrentNode());
            assertTrue(runtime.taxi().isAvailable());
            assertFalse(runtime.taxi().isMoving());
            assertFalse(runtime.taxi().hasPassenger());

            assertTrue(
                    runtime.taxi().getCurrentRequest().isEmpty()
            );

            assertTrue(
                    runtime.taxi().getLastCompletedRequestId().isEmpty()
            );

            // Verify that the taxi remains ready without new demand

            runtime.clock().tick(30.0);

            assertTrue(runtime.timerService().isReady());
        }
    }

    private void sendBelief(
            LocalAgArch taxi,
            String belief
    ) throws Exception {

        taxi.receiveMsg(
                new Message(
                        "tell",
                        "test_driver",
                        "taxi",
                        ASSyntax.parseLiteral(belief)
                )
        );
    }
}