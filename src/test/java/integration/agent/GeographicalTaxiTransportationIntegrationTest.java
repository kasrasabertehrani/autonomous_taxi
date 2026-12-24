package integration.agent;

import integration.support.JasonTestRunner;

import application.demand.DemandScheduleProvider;

import infra.bootstrap.SimulationBootstrap;
import infra.bootstrap.SimulationRuntime;
import infra.controller.dispatcher.JasonTaxiRequestDispatcher;
import infra.demand.DemandScenarios;
import infra.demand.ScriptedDemandScheduleProvider;

import jason.asSemantics.Message;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.infra.local.LocalAgArch;

import model.taxi.Movement;
import model.trip.RequestId;
import model.trip.TripRequest;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static integration.support.JasonIntegrationFixture.*;
import static integration.support.SimulationTestDefaults.DEFAULT_FARE_POLICY;
import static integration.support.SimulationTestDefaults.EMPTY_DEMAND_PROVIDER;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

class GeographicalTaxiTransportationIntegrationTest {

    private static final double TIMER_DEADLINE = 10.0;

    private static final String REQUEST_DISCARDED_OBSERVER =
            "-request_transportation(Id, P, D) "
                    + "<- +test_request_discarded(Id).";

    @Test
    void shouldAutonomouslyCompleteTransportationLifecycle()
            throws Exception {

        // Arrange
        try (SimulationRuntime runtime = createSelectionRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            LocalAgArch taxi = startRevenueAgent(runtime, runner);

            TripRequest request = TripRequest.direct(
                    new RequestId("request-1"),
                    B,
                    C
            );

            // Act: collect, select and accept the request

            submitAndSelectRequest(runtime, taxi, request);

            assertFalse(runtime.taxi().isAvailable());
            assertFalse(runtime.taxi().hasPassenger());

            awaitTransportationState(
                    taxi,
                    request,
                    "going_to_pickup"
            );

            // Travel towards pickup

            Movement pickupMovement = awaitMovement(
                    runtime,
                    taxi,
                    A,
                    B,
                    false
            );

            double pickupTravelTime =
                    pickupMovement.totalDistance() / TAXI_SPEED;

            // Advance halfway towards pickup

            runtime.clock().tick(pickupTravelTime * 0.5);

            assertTrue(runtime.taxi().isMoving());
            assertFalse(runtime.taxi().hasPassenger());
            assertEquals(A, runtime.taxi().getCurrentNode());

            assertTrue(
                    runtime.taxi()
                            .getLastCompletedRequestId()
                            .isEmpty()
            );

            // Complete the pickup route

            runtime.clock().tick(pickupTravelTime * 0.51);

            assertEquals(B, runtime.taxi().getCurrentNode());

            // Wait for autonomous pickup

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() -> runtime.taxi().hasPassenger());

            assertFalse(runtime.taxi().isAvailable());

            assertEquals(
                    Optional.of(request),
                    runtime.taxi().getCurrentRequest()
            );

            assertTrue(
                    runtime.taxi()
                            .getLastCompletedRequestId()
                            .isEmpty()
            );

            awaitTransportationState(
                    taxi,
                    request,
                    "transporting"
            );

            // Travel towards destination

            Movement destinationMovement = awaitMovement(
                    runtime,
                    taxi,
                    B,
                    C,
                    true
            );

            double destinationTravelTime =
                    destinationMovement.totalDistance() / TAXI_SPEED;

            // Advance halfway towards destination

            runtime.clock().tick(destinationTravelTime * 0.5);

            assertTrue(runtime.taxi().hasPassenger());
            assertTrue(runtime.taxi().isMoving());
            assertEquals(B, runtime.taxi().getCurrentNode());

            assertEquals(
                    Optional.of(request),
                    runtime.taxi().getCurrentRequest()
            );

            assertTrue(
                    runtime.taxi()
                            .getLastCompletedRequestId()
                            .isEmpty()
            );

            // Complete destination route

            runtime.clock().tick(destinationTravelTime * 0.51);

            assertEquals(C, runtime.taxi().getCurrentNode());

            // Assert successful transportation and collection reset

            verifyCompletedTransportation(
                    runtime,
                    taxi,
                    request
            );
        }
    }

    @Test
    void shouldRejectNewRequestWhileServingAnotherCustomer()
            throws Exception {

        // Arrange
        try (SimulationRuntime runtime = createSelectionRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            LocalAgArch taxi = startRevenueAgent(runtime, runner);

            TripRequest firstRequest = TripRequest.direct(
                    new RequestId("request-1"),
                    B,
                    C
            );

            submitAndSelectRequest(
                    runtime,
                    taxi,
                    firstRequest
            );

            awaitTransportationState(
                    taxi,
                    firstRequest,
                    "going_to_pickup"
            );

            Movement originalMovement = awaitMovement(
                    runtime,
                    taxi,
                    A,
                    B,
                    false
            );

            TripRequest secondRequest = TripRequest.direct(
                    new RequestId("request-2"),
                    A,
                    B
            );

            // Act
            assertFalse(
                    runtime.requestService()
                            .processRequest(secondRequest)
            );

            // Assert: the rejected request is not dispatched

            Literal rejectedRequest = requestBelief(secondRequest);

            await()
                    .during(Duration.ofMillis(300))
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            !agentBelieves(taxi, rejectedRequest)
                    );

            // Verify that the original commitment remains intact

            assertEquals(
                    Optional.of(firstRequest),
                    runtime.taxi().getCurrentRequest()
            );

            assertEquals(
                    Optional.of(originalMovement),
                    runtime.taxi().getActiveMovement()
            );

            assertFalse(runtime.taxi().isAvailable());
            assertFalse(runtime.taxi().hasPassenger());
            assertTrue(runtime.taxi().isMoving());

            assertTrue(runtime.timerService().isCompleted());
        }
    }

    @Test
    void shouldHandleUnsuccessfulAcceptanceOfUnreachableRequest()
            throws Exception {

        // Arrange
        long unreachableDestination = 250762010L;

        try (SimulationRuntime runtime = createSelectionRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            // Verify geographical assumptions

            assertFalse(
                    runtime.aStar()
                            .findPath(A, B)
                            .isEmpty()
            );

            assertTrue(
                    runtime.aStar()
                            .findPath(B, unreachableDestination)
                            .isEmpty()
            );

            LocalAgArch taxi = startRevenueAgent(
                    runtime,
                    runner,
                    REQUEST_DISCARDED_OBSERVER
            );

            TripRequest request = TripRequest.direct(
                    new RequestId("request-1"),
                    B,
                    unreachableDestination
            );

            // Normal admission must reject the infeasible request

            assertFalse(
                    runtime.requestService()
                            .processRequest(request)
            );

            assertTrue(runtime.timerService().isReady());

            assertFalse(
                    agentBelieves(taxi, requestBelief(request))
            );

            // Supply a synthetic valid estimate to ensure
            // that selection does not reject the request.

            provideEstimate(taxi, request);

            // Deliberately bypass normal admission to test
            // defensive acceptance of an infeasible request.

            assertTrue(
                    new JasonTaxiRequestDispatcher()
                            .dispatch(request)
            );

            // Complete the collection window

            expireCollectionWindow(runtime, taxi, request);

            // Assert that the selected request fails acceptance
            // and is discarded by the existing failure plan.

            Literal selectedCustomer = ASSyntax.parseLiteral(
                    "selected_customer(\"request-1\")"
            );

            Literal discardedRequest = ASSyntax.parseLiteral(
                    "test_request_discarded(\"request-1\")"
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(taxi, selectedCustomer)
                                    && agentBelieves(
                                    taxi,
                                    discardedRequest
                            )
                    );

            // Verify that no transportation commitment was made

            assertTrue(runtime.taxi().isAvailable());
            assertFalse(runtime.taxi().isMoving());
            assertFalse(runtime.taxi().hasPassenger());

            assertEquals(A, runtime.taxi().getCurrentNode());

            assertTrue(
                    runtime.taxi().getCurrentRequest().isEmpty()
            );

            assertTrue(
                    runtime.taxi()
                            .getLastCompletedRequestId()
                            .isEmpty()
            );

            // Verify agent beliefs

            assertFalse(
                    agentBelieves(taxi, requestBelief(request))
            );

            assertFalse(
                    agentBelieves(
                            taxi,
                            ASSyntax.parseLiteral(
                                    "current_request(_, _, _)"
                            )
                    )
            );

            assertTrue(
                    agentBelieves(
                            taxi,
                            ASSyntax.parseLiteral(
                                    "taxi_state(available)"
                            )
                    )
            );

            assertTrue(
                    agentBelieves(
                            taxi,
                            positionBelief(A)
                    )
            );
        }
    }

    @Test
    void shouldAutonomouslyServeTwoConsecutiveCustomers()
            throws Exception {

        // Arrange
        try (SimulationRuntime runtime = createSelectionRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            List<Long> secondRoute = runtime.aStar()
                    .findPath(C, B);

            assertTrue(secondRoute.size() > 1);

            LocalAgArch taxi = startRevenueAgent(runtime, runner);

            // First transportation request

            TripRequest firstRequest = TripRequest.direct(
                    new RequestId("request-1"),
                    B,
                    C
            );

            // First collection cycle

            submitAndSelectRequest(
                    runtime,
                    taxi,
                    firstRequest
            );

            completeNextMovement(
                    runtime,
                    taxi,
                    A,
                    B,
                    false
            );

            completeNextMovement(
                    runtime,
                    taxi,
                    B,
                    C,
                    true
            );

            verifyCompletedTransportation(
                    runtime,
                    taxi,
                    firstRequest
            );

            // Verify that completing transportation did not
            // remove the selected strategy.

            assertTrue(
                    agentBelieves(
                            taxi,
                            ASSyntax.parseLiteral(
                                    "selection_strategy(revenue_maximization)"
                            )
                    )
            );

            // Second transportation request

            TripRequest secondRequest = TripRequest.direct(
                    new RequestId("request-2"),
                    C,
                    B
            );

            // Second collection cycle

            submitAndSelectRequest(
                    runtime,
                    taxi,
                    secondRequest
            );

            // Taxi is already at the pickup location

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() -> runtime.taxi().hasPassenger());

            assertEquals(C, runtime.taxi().getCurrentNode());

            assertEquals(
                    Optional.of(secondRequest),
                    runtime.taxi().getCurrentRequest()
            );

            // Verify that the second route has started

            awaitMovement(
                    runtime,
                    taxi,
                    C,
                    secondRoute.get(1),
                    true
            );

            // Complete the entire geographical route

            runtime.clock().tick(3600.0);

            assertEquals(B, runtime.taxi().getCurrentNode());
            assertFalse(runtime.taxi().isMoving());

            assertTrue(
                    runtime.taxi().getActiveMovement().isEmpty()
            );

            // Assert final state and second collection reset

            verifyCompletedTransportation(
                    runtime,
                    taxi,
                    secondRequest
            );

            assertFalse(
                    agentBelieves(
                            taxi,
                            requestBelief(firstRequest)
                    )
            );

            assertFalse(
                    agentBelieves(
                            taxi,
                            requestBelief(secondRequest)
                    )
            );
        }
    }

    @Test
    void shouldAutonomouslyServeScheduledCustomer()
            throws Exception {

        // Arrange

        DemandScheduleProvider provider =
                new ScriptedDemandScheduleProvider(
                        DemandScenarios.basicTransportation()
                );

        TripRequest expectedRequest =
                provider.load()
                        .requests()
                        .getFirst()
                        .request();

        try (SimulationRuntime runtime =
                     createSelectionRuntime(provider);

             JasonTestRunner runner = createRunner(runtime)) {

            LocalAgArch taxi = startRevenueAgent(runtime, runner);

            provideEstimate(taxi, expectedRequest);

            // Before the scheduled release time

            runtime.clock().tick(4.0);

            assertTrue(
                    runtime.taxi().getCurrentRequest().isEmpty()
            );

            assertFalse(runtime.taxi().isMoving());
            assertTrue(runtime.timerService().isReady());

            // Release the customer at simulation time 5 seconds

            runtime.clock().tick(1.0);

            // Wait for collection and advance to its deadline

            expireCollectionWindow(
                    runtime,
                    taxi,
                    expectedRequest
            );

            // Wait for autonomous acceptance and navigation

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            runtime.taxi()
                                    .getCurrentRequest()
                                    .equals(Optional.of(expectedRequest))
                                    && runtime.taxi().isMoving()
                                    && !runtime.taxi().hasPassenger()
                    );

            // Complete the route towards pickup

            runtime.clock().tick(3600.0);

            // Wait for passenger pickup and departure

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            runtime.taxi().hasPassenger()
                                    && runtime.taxi().isMoving()
                    );

            assertEquals(
                    expectedRequest.pickupNodeId(),
                    runtime.taxi().getCurrentNode()
            );

            // Complete the route towards destination

            runtime.clock().tick(3600.0);

            // Assert successful transportation and collection reset

            verifyCompletedTransportation(
                    runtime,
                    taxi,
                    expectedRequest
            );
        }
    }

    @Test
    void shouldIndependentlySelectCustomersAcrossConsecutiveCycles()
            throws Exception {

        // Arrange
        try (SimulationRuntime runtime = createSelectionRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            LocalAgArch taxi = startRevenueAgent(runtime, runner);

            // First collection cycle

            TripRequest firstRequest = TripRequest.direct(
                    new RequestId("request-1"),
                    B,
                    C
            );

            TripRequest secondRequest = TripRequest.direct(
                    new RequestId("request-2"),
                    A,
                    B
            );

            provideEstimate(taxi, firstRequest, 600, 120);
            provideEstimate(taxi, secondRequest, 1000, 100);

            // Request 2 has the higher revenue rate

            collectAndSelect(
                    runtime,
                    taxi,
                    firstRequest,
                    secondRequest,
                    secondRequest
            );

            // Taxi is already at the selected pickup location

            completeNextMovement(
                    runtime,
                    taxi,
                    A,
                    B,
                    true
            );

            verifyCompletedTransportation(
                    runtime,
                    taxi,
                    secondRequest
            );

            long incomeAfterFirstJourney =
                    runtime.taxi()
                            .getSnapshot()
                            .earnedIncomeCents();

            assertTrue(incomeAfterFirstJourney > 0);

            // Second collection cycle

            TripRequest thirdRequest = TripRequest.direct(
                    new RequestId("request-3"),
                    B,
                    C
            );

            TripRequest fourthRequest = TripRequest.direct(
                    new RequestId("request-4"),
                    C,
                    B
            );

            provideEstimate(taxi, thirdRequest, 1000, 100);
            provideEstimate(taxi, fourthRequest, 600, 120);

            // Request 3 has the higher revenue rate

            collectAndSelect(
                    runtime,
                    taxi,
                    thirdRequest,
                    fourthRequest,
                    thirdRequest
            );

            // Taxi is already at the selected pickup location

            completeNextMovement(
                    runtime,
                    taxi,
                    B,
                    C,
                    true
            );

            verifyCompletedTransportation(
                    runtime,
                    taxi,
                    thirdRequest
            );

            // Assert cumulative income

            long finalIncome =
                    runtime.taxi()
                            .getSnapshot()
                            .earnedIncomeCents();

            assertTrue(finalIncome > incomeAfterFirstJourney);

            // Verify final environmental state

            assertEquals(C, runtime.taxi().getCurrentNode());

            assertEquals(
                    Optional.of(thirdRequest.requestId()),
                    runtime.taxi().getLastCompletedRequestId()
            );

            assertTrue(runtime.taxi().isAvailable());
            assertFalse(runtime.taxi().isMoving());
            assertFalse(runtime.taxi().hasPassenger());
            assertTrue(runtime.timerService().isReady());

            // Selection strategy must remain unchanged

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

    // Runtime helpers



    private SimulationRuntime createSelectionRuntime()
            throws Exception {

        return createSelectionRuntime(
                EMPTY_DEMAND_PROVIDER
        );
    }

    private SimulationRuntime createSelectionRuntime(
            DemandScheduleProvider provider
    ) throws Exception {

        return new SimulationBootstrap().initialize(
                "/filtered_map.osm",
                A,
                TAXI_SPEED,
                50,
                TIMER_DEADLINE,
                DEFAULT_FARE_POLICY,
                provider
        );
    }

    // Agent configuration helpers

    private LocalAgArch startRevenueAgent(
            SimulationRuntime runtime,
            JasonTestRunner runner,
            String... plans
    ) throws Exception {

        LocalAgArch taxi = startAgent(
                runner,
                TAXI_CONFIG,
                plans
        );

        awaitReadyForRequests(runtime, taxi, A);

        sendBelief(
                taxi,
                ASSyntax.parseLiteral(
                        "selection_strategy(revenue_maximization)"
                )
        );

        return taxi;
    }

    private void sendBelief(
            LocalAgArch taxi,
            Literal belief
    ) {

        taxi.receiveMsg(
                new Message(
                        "tell",
                        "test_driver",
                        "taxi",
                        belief
                )
        );

        await()
                .atMost(AGENT_TIMEOUT)
                .until(() -> agentBelieves(taxi, belief));
    }

    // Customer selection helpers

    private void provideEstimate(
            LocalAgArch taxi,
            TripRequest request
    ) {

        provideEstimate(taxi, request, 1000, 100);
    }

    private void provideEstimate(
            LocalAgArch taxi,
            TripRequest request,
            long fareCents,
            double serviceTimeSeconds
    ) {

        Literal estimate = ASSyntax.createLiteral(
                "request_estimate",
                ASSyntax.createString(request.requestId().id()),
                ASSyntax.createNumber(fareCents),
                ASSyntax.createNumber(serviceTimeSeconds)
        );

        sendBelief(taxi, estimate);
    }

    private void submitAndSelectRequest(
            SimulationRuntime runtime,
            LocalAgArch taxi,
            TripRequest request
    ) throws Exception {

        provideEstimate(taxi, request);

        assertTrue(
                runtime.requestService()
                        .processRequest(request)
        );

        expireCollectionWindow(runtime, taxi, request);

        await()
                .atMost(AGENT_TIMEOUT)
                .until(() ->
                        runtime.taxi()
                                .getCurrentRequest()
                                .equals(Optional.of(request))
                );

        assertTrue(runtime.timerService().isCompleted());
        assertFalse(runtime.taxi().isAvailable());
    }

    private void expireCollectionWindow(
            SimulationRuntime runtime,
            LocalAgArch taxi,
            TripRequest request
    ) throws Exception {

        Literal collecting = ASSyntax.parseLiteral(
                "collection_state(collecting)"
        );

        await()
                .atMost(AGENT_TIMEOUT)
                .until(() ->
                        runtime.timerService().isRunning()
                                && agentBelieves(taxi, collecting)
                                && agentBelieves(
                                taxi,
                                requestBelief(request)
                        )
                );

        // No commitment should exist before the deadline

        assertTrue(runtime.taxi().isAvailable());
        assertFalse(runtime.taxi().isMoving());

        assertTrue(
                runtime.taxi().getCurrentRequest().isEmpty()
        );

        runtime.clock().tick(TIMER_DEADLINE);
    }

    // Movement helpers

    private Movement awaitMovement(
            SimulationRuntime runtime,
            LocalAgArch taxi,
            long expectedFrom,
            long expectedTo,
            boolean expectedPassengerOnBoard
    ) {

        await()
                .atMost(AGENT_TIMEOUT)
                .until(() -> runtime.taxi().isMoving());

        Movement movement = runtime.taxi()
                .getActiveMovement()
                .orElseThrow();

        assertEquals(expectedFrom, movement.fromNodeId());
        assertEquals(expectedTo, movement.toNodeId());

        assertEquals(
                expectedPassengerOnBoard,
                runtime.taxi().hasPassenger()
        );

        Literal moving = ASSyntax.createLiteral(
                "moving",
                ASSyntax.createNumber(expectedFrom),
                ASSyntax.createNumber(expectedTo)
        );

        await()
                .atMost(AGENT_TIMEOUT)
                .until(() ->
                        agentBelieves(taxi, moving)
                                && agentBelieves(
                                taxi,
                                positionBelief(expectedFrom)
                        )
                );

        return movement;
    }

    private void completeNextMovement(
            SimulationRuntime runtime,
            LocalAgArch taxi,
            long expectedFrom,
            long expectedTo,
            boolean expectedPassengerOnBoard
    ) {

        Movement movement = awaitMovement(
                runtime,
                taxi,
                expectedFrom,
                expectedTo,
                expectedPassengerOnBoard
        );

        runtime.clock().tick(
                (movement.totalDistance() / TAXI_SPEED) * 1.01
        );

        assertEquals(
                expectedTo,
                runtime.taxi().getCurrentNode()
        );
    }

    // Transportation assertions

    private void awaitTransportationState(
            LocalAgArch taxi,
            TripRequest request,
            String status
    ) {

        Literal expectedStatus = ASSyntax.createLiteral(
                "taxi_state",
                ASSyntax.createAtom(status)
        );

        Literal expectedRequest = ASSyntax.createLiteral(
                "current_request",
                ASSyntax.createString(request.requestId().id()),
                ASSyntax.createNumber(request.pickupNodeId()),
                ASSyntax.createNumber(request.destinationNodeId())
        );

        await()
                .atMost(AGENT_TIMEOUT)
                .until(() ->
                        agentBelieves(taxi, expectedStatus)
                                && agentBelieves(
                                taxi,
                                expectedRequest
                        )
                );
    }

    private void verifyCompletedTransportation(
            SimulationRuntime runtime,
            LocalAgArch taxi,
            TripRequest request
    ) throws Exception {

        await()
                .atMost(AGENT_TIMEOUT)
                .until(() ->
                        runtime.taxi()
                                .getLastCompletedRequestId()
                                .equals(
                                        Optional.of(
                                                request.requestId()
                                        )
                                )
                );

        assertEquals(
                request.destinationNodeId(),
                runtime.taxi().getCurrentNode()
        );

        assertTrue(runtime.taxi().isAvailable());
        assertFalse(runtime.taxi().hasPassenger());
        assertFalse(runtime.taxi().isMoving());

        assertTrue(
                runtime.taxi().getCurrentRequest().isEmpty()
        );

        assertTrue(
                runtime.taxi().getActiveMovement().isEmpty()
        );

        awaitReadyForRequests(
                runtime,
                taxi,
                request.destinationNodeId()
        );
    }

    private void awaitReadyForRequests(
            SimulationRuntime runtime,
            LocalAgArch taxi,
            long expectedPosition
    ) throws Exception {

        Literal ready = ASSyntax.parseLiteral(
                "collection_state(ready)"
        );

        Literal available = ASSyntax.parseLiteral(
                "taxi_state(available)"
        );

        Literal transporting = ASSyntax.parseLiteral(
                "taxi_state(transporting)"
        );

        Literal currentRequest = ASSyntax.parseLiteral(
                "current_request(_, _, _)"
        );

        Literal moving = ASSyntax.parseLiteral(
                "moving(_, _)"
        );

        Literal requests = ASSyntax.parseLiteral(
                "request_transportation(_, _, _)"
        );

        Literal estimates = ASSyntax.parseLiteral(
                "request_estimate(_, _, _)"
        );

        Literal completedCollection = ASSyntax.parseLiteral(
                "collection_completed(_)"
        );

        Literal selectedCustomer = ASSyntax.parseLiteral(
                "selected_customer(_)"
        );

        await()
                .atMost(AGENT_TIMEOUT)
                .until(() ->
                        runtime.timerService().isReady()
                                && agentBelieves(taxi, ready)
                                && agentBelieves(taxi, available)
                                && agentBelieves(
                                taxi,
                                positionBelief(expectedPosition)
                        )
                                && !agentBelieves(taxi, transporting)
                                && !agentBelieves(taxi, currentRequest)
                                && !agentBelieves(taxi, moving)
                                && !agentBelieves(taxi, requests)
                                && !agentBelieves(taxi, estimates)
                                && !agentBelieves(taxi, completedCollection)
                                && !agentBelieves(taxi, selectedCustomer)
                );
    }

    // Belief helpers

    private Literal requestBelief(TripRequest request) {

        return ASSyntax.createLiteral(
                "request_transportation",
                ASSyntax.createString(request.requestId().id()),
                ASSyntax.createNumber(request.pickupNodeId()),
                ASSyntax.createNumber(request.destinationNodeId())
        );
    }

    private Literal positionBelief(long nodeId) {

        return ASSyntax.createLiteral(
                "position",
                ASSyntax.createNumber(nodeId)
        );
    }

    private void collectAndSelect(
            SimulationRuntime runtime,
            LocalAgArch taxi,
            TripRequest firstRequest,
            TripRequest secondRequest,
            TripRequest expectedSelection
    ) throws Exception {

        // Submit the first candidate

        assertTrue(
                runtime.requestService()
                        .processRequest(firstRequest)
        );

        await()
                .atMost(AGENT_TIMEOUT)
                .until(() ->
                        runtime.timerService().isRunning()
                                && agentBelieves(
                                taxi,
                                requestBelief(firstRequest)
                        )
                );

        // Submit the second candidate

        assertTrue(
                runtime.requestService()
                        .processRequest(secondRequest)
        );

        // Ensure both candidates have been received

        await()
                .atMost(AGENT_TIMEOUT)
                .until(() ->
                        agentBelieves(
                                taxi,
                                requestBelief(firstRequest)
                        )
                                && agentBelieves(
                                taxi,
                                requestBelief(secondRequest)
                        )
                );

        // Complete customer collection

        expireCollectionWindow(
                runtime,
                taxi,
                expectedSelection
        );

        Literal selectedCustomer = ASSyntax.createLiteral(
                "selected_customer",
                ASSyntax.createString(
                        expectedSelection.requestId().id()
                )
        );

        // Verify autonomous selection and acceptance

        await()
                .atMost(AGENT_TIMEOUT)
                .until(() ->
                        agentBelieves(taxi, selectedCustomer)
                                && runtime.taxi()
                                .getCurrentRequest()
                                .equals(
                                        Optional.of(expectedSelection)
                                )
                );

        assertFalse(runtime.taxi().isAvailable());
        assertTrue(runtime.timerService().isCompleted());
    }
}