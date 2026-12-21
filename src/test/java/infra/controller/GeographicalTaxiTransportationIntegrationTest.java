package infra.controller;

import application.demand.DemandScheduleProvider;
import infra.bootstrap.SimulationRuntime;

import infra.controller.dispatcher.JasonTaxiRequestDispatcher;
import infra.demand.DemandScenarios;
import infra.demand.ScriptedDemandScheduleProvider;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.infra.local.LocalAgArch;

import model.request.RequestId;

import model.taxi.Movement;
import model.trip.TripRequest;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static infra.controller.JasonIntegrationFixture.*;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

class GeographicalTaxiTransportationIntegrationTest {

    private static final String REQUEST_DISCARDED_OBSERVER =
            "-request_transportation(Id, P, D) <- +test_request_discarded(Id).";

    @Test
    void shouldAutonomouslyCompleteTransportationLifecycle()
            throws Exception {

        // Arrange
        try (SimulationRuntime runtime = createRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            LocalAgArch taxi = startAgent(runner, TAXI_CONFIG,
                    REQUEST_DISCARDED_OBSERVER);

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            Literal availableStatus = ASSyntax.parseLiteral(
                    "taxi_state(available)"
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(taxi, initialPosition)
                                    && agentBelieves(taxi, availableStatus)
                    );

            RequestId requestId = new RequestId("request-1");

            TripRequest request = new TripRequest(
                    requestId,
                    B,
                    C,
                    List.of(),
                    List.of()
            );

            // Act
            assertTrue(
                    runtime.requestService()
                            .processRequest(request)
            );

            // Wait for autonomous acceptance before advancing time.
            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() -> runtime.taxi().getCurrentRequest()
                            .equals(Optional.of(request)));

            assertFalse(runtime.taxi().isAvailable());
            assertFalse(runtime.taxi().hasPassenger());

            Literal goingToPickup = ASSyntax.parseLiteral(
                    "taxi_state(going_to_pickup)"
            );
            Literal expectedRequest = ASSyntax.createLiteral(
                    "current_request",
                    ASSyntax.createString(requestId.id()),
                    ASSyntax.createNumber(B),
                    ASSyntax.createNumber(C)
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() -> agentBelieves(taxi, goingToPickup)
                            && agentBelieves(taxi, expectedRequest));

            // Wait for movement towards pickup
            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() -> runtime.taxi().isMoving());

            Movement pickupMovement = runtime.taxi()
                    .getActiveMovement()
                    .orElseThrow();

            assertEquals(A, pickupMovement.fromNodeId());
            assertEquals(B, pickupMovement.toNodeId());

            assertFalse(runtime.taxi().hasPassenger());
            assertEquals(A, runtime.taxi().getCurrentNode());

            Literal movingToPickup = ASSyntax.createLiteral(
                    "moving", ASSyntax.createNumber(A), ASSyntax.createNumber(B)
            );
            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() -> agentBelieves(taxi, movingToPickup));

            double pickupTravelTime = pickupMovement.totalDistance() / TAXI_SPEED;
            runtime.clock().tick(pickupTravelTime * 0.5);

            assertTrue(runtime.taxi().isMoving());
            assertFalse(runtime.taxi().hasPassenger());
            assertEquals(A, runtime.taxi().getCurrentNode());
            assertTrue(runtime.taxi().getLastCompletedRequestId().isEmpty());

            // Complete movement towards pickup.
            runtime.clock().tick(pickupTravelTime * 0.51);
            assertEquals(B, runtime.taxi().getCurrentNode());

            // Wait for autonomous pickup
            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() -> runtime.taxi().hasPassenger());

            assertEquals(B, runtime.taxi().getCurrentNode());
            assertFalse(runtime.taxi().isAvailable());
            assertEquals(Optional.of(request), runtime.taxi().getCurrentRequest());
            assertTrue(runtime.taxi().getLastCompletedRequestId().isEmpty());

            Literal positionB = ASSyntax.createLiteral(
                    "position", ASSyntax.createNumber(B)
            );
            Literal transporting = ASSyntax.parseLiteral("taxi_state(transporting)");
            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() -> agentBelieves(taxi, positionB)
                            && agentBelieves(taxi, transporting)
                            && agentBelieves(taxi, expectedRequest));

            // Wait for movement towards destination
            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() -> runtime.taxi().isMoving());

            Movement destinationMovement = runtime.taxi()
                    .getActiveMovement()
                    .orElseThrow();

            assertEquals(B, destinationMovement.fromNodeId());
            assertEquals(C, destinationMovement.toNodeId());

            assertTrue(runtime.taxi().hasPassenger());

            Literal movingToDestination = ASSyntax.createLiteral(
                    "moving", ASSyntax.createNumber(B), ASSyntax.createNumber(C)
            );
            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() -> agentBelieves(taxi, movingToDestination)
                            && agentBelieves(taxi, transporting));

            // Advance time halfway towards destination
            runtime.clock().tick(
                    (destinationMovement.totalDistance() / TAXI_SPEED)
                            * 0.5
            );

            assertTrue(runtime.taxi().hasPassenger());
            assertTrue(runtime.taxi().isMoving());
            assertEquals(B, runtime.taxi().getCurrentNode());
            assertEquals(Optional.of(request), runtime.taxi().getCurrentRequest());

            assertTrue(
                    runtime.taxi()
                            .getLastCompletedRequestId()
                            .isEmpty()
            );

            // Complete movement towards destination
            runtime.clock().tick(
                    (destinationMovement.totalDistance() / TAXI_SPEED)
                            * 0.51
            );

            assertEquals(C, runtime.taxi().getCurrentNode());

            // Assert autonomous request completion
            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            runtime.taxi()
                                    .getLastCompletedRequestId()
                                    .equals(Optional.of(requestId))
                    );

            // Verify final domain state
            assertEquals(C, runtime.taxi().getCurrentNode());
            assertTrue(runtime.taxi().isAvailable());
            assertFalse(runtime.taxi().hasPassenger());
            assertFalse(runtime.taxi().isMoving());
            assertTrue(runtime.taxi().getCurrentRequest().isEmpty());

            // Verify final agent beliefs
            Literal finalPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(C)
            );

            Literal currentRequest =
                    ASSyntax.parseLiteral(
                            "current_request(_, _, _)"
                    );

            Literal transportingStatus =
                    ASSyntax.parseLiteral(
                            "taxi_state(transporting)"
                    );

            Literal moving =
                    ASSyntax.parseLiteral(
                            "moving(_, _)"
                    );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(taxi, finalPosition)
                                    && agentBelieves(taxi, availableStatus)
                                    && !agentBelieves(taxi, currentRequest)
                                    && !agentBelieves(taxi, transportingStatus)
                                    && !agentBelieves(taxi, moving)
                    );

            // Verify that the processed request has been discarded
            Literal discardedRequest = ASSyntax.parseLiteral(
                    "test_request_discarded(\"request-1\")"
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(taxi, discardedRequest)
                    );

            Literal completedRequest = ASSyntax.createLiteral(
                    "request_transportation",
                    ASSyntax.createString("request-1"),
                    ASSyntax.createNumber(B),
                    ASSyntax.createNumber(C)
            );

            assertFalse(agentBelieves(taxi, completedRequest));
        }
    }
    @Test
    void shouldRejectNewRequestWhileServingAnotherCustomer()
            throws Exception {

        // Arrange
        try (SimulationRuntime runtime = createRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            LocalAgArch taxi = startAgent(runner, TAXI_CONFIG,
                    REQUEST_DISCARDED_OBSERVER);

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            Literal availableStatus = ASSyntax.parseLiteral(
                    "taxi_state(available)"
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(taxi, initialPosition)
                                    && agentBelieves(taxi, availableStatus)
                    );

            TripRequest firstRequest = new TripRequest(
                    new RequestId("request-1"),
                    B,
                    C,
                    List.of(),
                    List.of()
            );

            assertTrue(
                    runtime.requestService()
                            .processRequest(firstRequest)
            );

            // Wait until the Taxi starts serving the first request
            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() -> runtime.taxi().isMoving());

            Literal occupiedStatus = ASSyntax.parseLiteral(
                    "taxi_state(going_to_pickup)"
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(taxi, occupiedStatus)
                    );

            Movement originalMovement = runtime.taxi()
                    .getActiveMovement()
                    .orElseThrow();

            TripRequest secondRequest = new TripRequest(
                    new RequestId("request-2"),
                    A,
                    B,
                    List.of(),
                    List.of()
            );

            // Act
            assertFalse(
                    runtime.requestService()
                            .processRequest(secondRequest)
            );

            assertTrue(
                    new JasonTaxiRequestDispatcher()
                            .dispatch(secondRequest)
            );

            // Assert that the agent discards the second request
            Literal discardedRequest = ASSyntax.parseLiteral(
                    "test_request_discarded(\"request-2\")"
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(taxi, discardedRequest)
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

            Literal rejectedRequest = ASSyntax.parseLiteral(
                    "request_transportation(\"request-2\","
                            + A + "," + B + ")"
            );

            assertFalse(agentBelieves(taxi, rejectedRequest));
        }
    }
    @Test
    void shouldHandleUnsuccessfulAcceptanceOfUnreachableRequest()
            throws Exception {

        // Arrange
        long unreachableDestination = 250762010L;

        try (SimulationRuntime runtime = createRuntime();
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

            LocalAgArch taxi = startAgent(runner, TAXI_CONFIG,
                    REQUEST_DISCARDED_OBSERVER);

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            Literal availableStatus = ASSyntax.parseLiteral(
                    "taxi_state(available)"
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(taxi, initialPosition)
                                    && agentBelieves(taxi, availableStatus)
                    );

            TripRequest request = new TripRequest(
                    new RequestId("request-1"),
                    B,
                    unreachableDestination,
                    List.of(),
                    List.of()
            );

            // Act
            assertFalse(
                    runtime.requestService()
                            .processRequest(request)
            );
            assertTrue(
                    new JasonTaxiRequestDispatcher()
                            .dispatch(request)
            );

            // Assert that the unsuccessful request is discarded
            Literal discardedRequest = ASSyntax.parseLiteral(
                    "test_request_discarded(\"request-1\")"
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(taxi, discardedRequest)
                    );

            // Verify that no transportation commitment was established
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

            // Verify the agent's beliefs
            Literal unsuccessfulRequest = ASSyntax.createLiteral(
                    "request_transportation",
                    ASSyntax.createString("request-1"),
                    ASSyntax.createNumber(B),
                    ASSyntax.createNumber(unreachableDestination)
            );

            Literal currentRequest = ASSyntax.parseLiteral(
                    "current_request(_, _, _)"
            );

            assertFalse(agentBelieves(taxi, unsuccessfulRequest));
            assertFalse(agentBelieves(taxi, currentRequest));
            assertTrue(agentBelieves(taxi, availableStatus));
            assertTrue(agentBelieves(taxi, initialPosition));
        }
    }
    private void completeNextMovement(
            SimulationRuntime runtime,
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

        runtime.clock().tick(
                (movement.totalDistance() / TAXI_SPEED) * 1.01
        );

        assertEquals(
                expectedTo,
                runtime.taxi().getCurrentNode()
        );
    }
    @Test
    void shouldAutonomouslyServeTwoConsecutiveCustomers()
            throws Exception {

        // Arrange
        try (SimulationRuntime runtime = createRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            // Verify that the second journey is feasible
            List<Long> secondRoute = runtime.aStar()
                    .findPath(C, B);

            assertTrue(secondRoute.size() > 1);

            LocalAgArch taxi = startAgent(runner, TAXI_CONFIG);

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            Literal availableStatus = ASSyntax.parseLiteral(
                    "taxi_state(available)"
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(taxi, initialPosition)
                                    && agentBelieves(taxi, availableStatus)
                    );

            // First transportation request

            RequestId firstId = new RequestId("request-1");

            TripRequest firstRequest = new TripRequest(
                    firstId,
                    B,
                    C,
                    List.of(),
                    List.of()
            );

            assertTrue(
                    runtime.requestService()
                            .processRequest(firstRequest)
            );

            // Travel to pickup and destination
            completeNextMovement(runtime, A, B, false);
            completeNextMovement(runtime, B, C, true);

            // Verify first request completion
            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            runtime.taxi()
                                    .getLastCompletedRequestId()
                                    .equals(Optional.of(firstId))
                    );

            assertEquals(C, runtime.taxi().getCurrentNode());
            assertTrue(runtime.taxi().isAvailable());
            assertFalse(runtime.taxi().hasPassenger());
            assertFalse(runtime.taxi().isMoving());
            assertTrue(runtime.taxi().getCurrentRequest().isEmpty());

            Literal firstRequestBelief = ASSyntax.createLiteral(
                    "request_transportation",
                    ASSyntax.createString("request-1"),
                    ASSyntax.createNumber(B),
                    ASSyntax.createNumber(C)
            );

            Literal positionC = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(C)
            );

            Literal currentRequest = ASSyntax.parseLiteral(
                    "current_request(_, _, _)"
            );

            // Wait until the agent is ready for another request
            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(taxi, availableStatus)
                                    && agentBelieves(taxi, positionC)
                                    && !agentBelieves(taxi, firstRequestBelief)
                                    && !agentBelieves(taxi, currentRequest)
                    );

            // Second transportation request

            RequestId secondId = new RequestId("request-2");

            TripRequest secondRequest = new TripRequest(
                    secondId,
                    C,
                    B,
                    List.of(),
                    List.of()
            );

            assertTrue(
                    runtime.requestService()
                            .processRequest(secondRequest)
            );

            // The taxi is already at the pickup location
            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() -> runtime.taxi().hasPassenger());

            assertEquals(C, runtime.taxi().getCurrentNode());

            assertEquals(
                    Optional.of(secondRequest),
                    runtime.taxi().getCurrentRequest()
            );

            // Wait until the taxi initiates the second journey
            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            runtime.taxi()
                                    .getActiveMovement()
                                    .map(movement ->
                                            movement.fromNodeId() == C
                                                    && movement.toNodeId()
                                                    == secondRoute.get(1)
                                    )
                                    .orElse(false)
                    );

            assertTrue(runtime.taxi().hasPassenger());
            assertTrue(runtime.taxi().isMoving());

            // Complete the entire route in a single clock tick
            runtime.clock().tick(3600.0);

            assertEquals(B, runtime.taxi().getCurrentNode());
            assertFalse(runtime.taxi().isMoving());
            assertTrue(runtime.taxi().getActiveMovement().isEmpty());

            // Verify second request completion
            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            runtime.taxi()
                                    .getLastCompletedRequestId()
                                    .equals(Optional.of(secondId))
                    );

            // Verify final environmental state
            assertEquals(B, runtime.taxi().getCurrentNode());

            assertTrue(runtime.taxi().isAvailable());
            assertFalse(runtime.taxi().hasPassenger());
            assertFalse(runtime.taxi().isMoving());
            assertTrue(runtime.taxi().getCurrentRequest().isEmpty());

            // Verify final agent beliefs
            Literal positionB = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(B)
            );

            Literal secondRequestBelief = ASSyntax.createLiteral(
                    "request_transportation",
                    ASSyntax.createString("request-2"),
                    ASSyntax.createNumber(C),
                    ASSyntax.createNumber(B)
            );

            Literal moving = ASSyntax.parseLiteral(
                    "moving(_, _)"
            );

            Literal transportingStatus = ASSyntax.parseLiteral(
                    "taxi_state(transporting)"
            );

            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(taxi, availableStatus)
                                    && agentBelieves(taxi, positionB)
                                    && !agentBelieves(taxi, firstRequestBelief)
                                    && !agentBelieves(taxi, secondRequestBelief)
                                    && !agentBelieves(taxi, currentRequest)
                                    && !agentBelieves(taxi, moving)
                                    && !agentBelieves(taxi, transportingStatus)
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

        try (SimulationRuntime runtime = createRuntime(provider);
             JasonTestRunner runner = createRunner(runtime)) {

            LocalAgArch taxi = startAgent(runner, TAXI_CONFIG);

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            Literal availableStatus =
                    ASSyntax.parseLiteral(
                            "taxi_state(available)"
                    );

            // Wait until the agent is ready
            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            agentBelieves(taxi, initialPosition)
                                    && agentBelieves(
                                    taxi,
                                    availableStatus
                            )
                    );

            // Before scheduled release time
            runtime.clock().tick(4.0);

            assertTrue(
                    runtime.taxi()
                            .getCurrentRequest()
                            .isEmpty()
            );

            assertFalse(runtime.taxi().isMoving());

            // Release customer at simulation time 5 seconds
            runtime.clock().tick(1.0);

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

            // Complete route towards pickup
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

            // Complete route towards destination
            runtime.clock().tick(3600.0);

            // Wait for autonomous drop-off
            await()
                    .atMost(AGENT_TIMEOUT)
                    .until(() ->
                            runtime.taxi()
                                    .getLastCompletedRequestId()
                                    .equals(
                                            Optional.of(
                                                    expectedRequest.requestId()
                                            )
                                    )
                    );

            // Assert
            assertEquals(
                    expectedRequest.destinationNodeId(),
                    runtime.taxi().getCurrentNode()
            );

            assertTrue(runtime.taxi().isAvailable());
            assertFalse(runtime.taxi().isMoving());
            assertFalse(runtime.taxi().hasPassenger());

            assertTrue(
                    runtime.taxi()
                            .getCurrentRequest()
                            .isEmpty()
            );
        }
    }

}