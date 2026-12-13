package controller;

import bootstrap.SimulationBootstrap;
import bootstrap.SimulationRuntime;

import jason.asSemantics.Unifier;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.infra.local.LocalAgArch;

import model.request.GeographicalTransportationRequest;
import model.request.RequestId;

import model.taxi.Movement;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

class GeographicalTaxiTransportationIntegrationTest {

    private static final long A = 9168219141L;
    private static final long B = 2400707716L;
    private static final long C = 1455212850L;

    private static final double TAXI_SPEED = 10.0;

    @Test
    void shouldAutonomouslyAcceptTransportationRequest()
            throws Exception {

        // Arrange
        try (
                SimulationRuntime runtime =
                        new SimulationBootstrap().initialize(
                                "/filtered_map.osm",
                                A,
                                TAXI_SPEED,
                                50
                        );

                JasonTestRunner runner =
                        new JasonTestRunner(
                                new GeographicalTaxiEnvironment(runtime)
                        )
        ) {

            int result = runner.init(new String[]{
                    "src/test/resources/geographical_transportation_test.mas2j",
                    "--no-net"
            });

            assertEquals(0, result);

            runner.create();

            LocalAgArch taxi = runner.getAg("taxi");

            assertNotNull(taxi);

            runner.start();

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            Literal availableStatus =
                    ASSyntax.parseLiteral(
                            "taxi_state(available)"
                    );

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            agentBelieves(taxi, initialPosition)
                                    && agentBelieves(taxi, availableStatus)
                    );

            GeographicalTransportationRequest request =
                    new GeographicalTransportationRequest(
                            new RequestId("request-1"),
                            B,
                            C
                    );

            // Act
            assertTrue(
                    runtime.requestService()
                            .processRequest(request)
            );

            // Assert actual domain state
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            runtime.taxi()
                                    .getCurrentRequest()
                                    .equals(Optional.of(request))
                    );

            assertFalse(runtime.taxi().isAvailable());
            assertFalse(runtime.taxi().hasPassenger());

            // Assert agent's environmental beliefs
            Literal expectedStatus =
                    ASSyntax.parseLiteral(
                            "taxi_state(going_to_pickup)"
                    );

            Literal expectedRequest = ASSyntax.createLiteral(
                    "current_request",
                    ASSyntax.createString("request-1"),
                    ASSyntax.createNumber(B),
                    ASSyntax.createNumber(C)
            );

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            agentBelieves(taxi, expectedStatus)
                                    && agentBelieves(taxi, expectedRequest)
                    );
        }
    }

    @Test
    void shouldAutonomouslyNavigateTowardsPickupLocation()
            throws Exception {

        // Arrange
        try (
                SimulationRuntime runtime =
                        new SimulationBootstrap().initialize(
                                "/filtered_map.osm",
                                A,
                                TAXI_SPEED,
                                50
                        );

                JasonTestRunner runner =
                        new JasonTestRunner(
                                new GeographicalTaxiEnvironment(runtime)
                        )
        ) {

            int result = runner.init(new String[]{
                    "src/test/resources/geographical_transportation_test.mas2j",
                    "--no-net"
            });

            assertEquals(0, result);

            runner.create();

            LocalAgArch taxi = runner.getAg("taxi");

            assertNotNull(taxi);

            runner.start();

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            Literal availableStatus = ASSyntax.parseLiteral(
                    "taxi_state(available)"
            );

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            agentBelieves(taxi, initialPosition)
                                    && agentBelieves(taxi, availableStatus)
                    );

            GeographicalTransportationRequest request =
                    new GeographicalTransportationRequest(
                            new RequestId("request-1"),
                            B,
                            C
                    );

            // Act
            assertTrue(
                    runtime.requestService()
                            .processRequest(request)
            );

            // Assert autonomous request acceptance
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            runtime.taxi()
                                    .getCurrentRequest()
                                    .equals(Optional.of(request))
                    );

            // Assert autonomous movement initiation
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> runtime.taxi().isMoving());

            Movement movement = runtime.taxi()
                    .getActiveMovement()
                    .orElseThrow();

            assertEquals(A, movement.fromNodeId());
            assertEquals(B, movement.toNodeId());

            assertFalse(runtime.taxi().hasPassenger());

            // Verify the agent perceives its movement
            Literal expectedMovement = ASSyntax.createLiteral(
                    "moving",
                    ASSyntax.createNumber(A),
                    ASSyntax.createNumber(B)
            );

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            agentBelieves(taxi, expectedMovement)
                    );

            // Advance simulated time until arrival
            runtime.clock().tick(
                    (movement.totalDistance() / TAXI_SPEED) * 1.01
            );

            // Verify actual arrival
            assertEquals(B, runtime.taxi().getCurrentNode());

            // Verify the agent perceives its arrival
            Literal expectedPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(B)
            );

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            agentBelieves(taxi, expectedPosition)
                    );
        }
    }
    @Test
    void shouldAutonomouslyPickUpPassengerAfterArrival()
            throws Exception {

        // Arrange
        try (
                SimulationRuntime runtime =
                        new SimulationBootstrap().initialize(
                                "/filtered_map.osm",
                                A,
                                TAXI_SPEED,
                                50
                        );

                JasonTestRunner runner =
                        new JasonTestRunner(
                                new GeographicalTaxiEnvironment(runtime)
                        )
        ) {

            int result = runner.init(new String[]{
                    "src/test/resources/geographical_transportation_test.mas2j",
                    "--no-net"
            });

            assertEquals(0, result);

            runner.create();

            LocalAgArch taxi = runner.getAg("taxi");

            assertNotNull(taxi);

            runner.start();

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            Literal availableStatus = ASSyntax.parseLiteral(
                    "taxi_state(available)"
            );

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            agentBelieves(taxi, initialPosition)
                                    && agentBelieves(taxi, availableStatus)
                    );

            GeographicalTransportationRequest request =
                    new GeographicalTransportationRequest(
                            new RequestId("request-1"),
                            B,
                            C
                    );

            // Act
            assertTrue(
                    runtime.requestService()
                            .processRequest(request)
            );

            // Wait for autonomous movement towards pickup
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> runtime.taxi().isMoving());

            Movement movement = runtime.taxi()
                    .getActiveMovement()
                    .orElseThrow();

            assertEquals(A, movement.fromNodeId());
            assertEquals(B, movement.toNodeId());

            assertFalse(runtime.taxi().hasPassenger());

            // Advance time partially
            runtime.clock().tick(
                    (movement.totalDistance() / TAXI_SPEED) * 0.5
            );

            assertTrue(runtime.taxi().isMoving());
            assertFalse(runtime.taxi().hasPassenger());

            // Complete movement towards pickup
            runtime.clock().tick(
                    (movement.totalDistance() / TAXI_SPEED) * 0.51
            );

            // Assert autonomous pickup
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> runtime.taxi().hasPassenger());

            assertEquals(B, runtime.taxi().getCurrentNode());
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

            // Verify the agent perceives the new state
            Literal transportingStatus = ASSyntax.parseLiteral(
                    "taxi_state(transporting)"
            );

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            agentBelieves(taxi, transportingStatus)
                    );
        }
    }
    @Test
    void shouldAutonomouslyNavigateTowardsDestinationAfterPickup()
            throws Exception {

        // Arrange
        try (
                SimulationRuntime runtime =
                        new SimulationBootstrap().initialize(
                                "/filtered_map.osm",
                                A,
                                TAXI_SPEED,
                                50
                        );

                JasonTestRunner runner =
                        new JasonTestRunner(
                                new GeographicalTaxiEnvironment(runtime)
                        )
        ) {

            int result = runner.init(new String[]{
                    "src/test/resources/geographical_transportation_test.mas2j",
                    "--no-net"
            });

            assertEquals(0, result);

            runner.create();

            LocalAgArch taxi = runner.getAg("taxi");

            assertNotNull(taxi);

            runner.start();

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            Literal availableStatus = ASSyntax.parseLiteral(
                    "taxi_state(available)"
            );

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            agentBelieves(taxi, initialPosition)
                                    && agentBelieves(taxi, availableStatus)
                    );

            GeographicalTransportationRequest request =
                    new GeographicalTransportationRequest(
                            new RequestId("request-1"),
                            B,
                            C
                    );

            // Act
            assertTrue(
                    runtime.requestService()
                            .processRequest(request)
            );

            // Wait for autonomous movement towards pickup
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> runtime.taxi().isMoving());

            Movement pickupMovement = runtime.taxi()
                    .getActiveMovement()
                    .orElseThrow();

            assertEquals(A, pickupMovement.fromNodeId());
            assertEquals(B, pickupMovement.toNodeId());

            // Complete movement towards pickup
            runtime.clock().tick(
                    (pickupMovement.totalDistance() / TAXI_SPEED)
                            * 1.01
            );

            // Wait for autonomous pickup
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> runtime.taxi().hasPassenger());

            // Wait for autonomous movement towards destination
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> runtime.taxi().isMoving());

            Movement destinationMovement = runtime.taxi()
                    .getActiveMovement()
                    .orElseThrow();

            assertEquals(B, destinationMovement.fromNodeId());
            assertEquals(C, destinationMovement.toNodeId());

            assertTrue(runtime.taxi().hasPassenger());
            assertFalse(runtime.taxi().isAvailable());

            assertEquals(
                    Optional.of(request),
                    runtime.taxi().getCurrentRequest()
            );

            // Verify the agent perceives the second movement
            Literal expectedMovement = ASSyntax.createLiteral(
                    "moving",
                    ASSyntax.createNumber(B),
                    ASSyntax.createNumber(C)
            );

            Literal transportingStatus = ASSyntax.parseLiteral(
                    "taxi_state(transporting)"
            );

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            agentBelieves(taxi, expectedMovement)
                                    && agentBelieves(taxi, transportingStatus)
                    );

            // Advance time halfway towards destination
            runtime.clock().tick(
                    (destinationMovement.totalDistance() / TAXI_SPEED)
                            * 0.5
            );

            assertTrue(runtime.taxi().isMoving());
            assertTrue(runtime.taxi().hasPassenger());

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

            // Verify actual arrival
            assertEquals(C, runtime.taxi().getCurrentNode());

            // Verify perceived arrival
            Literal expectedPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(C)
            );

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            agentBelieves(taxi, expectedPosition)
                    );
        }
    }
    @Test
    void shouldAutonomouslyDropOffPassengerAndCompleteRequest()
            throws Exception {

        // Arrange
        try (
                SimulationRuntime runtime =
                        new SimulationBootstrap().initialize(
                                "/filtered_map.osm",
                                A,
                                TAXI_SPEED,
                                50
                        );

                JasonTestRunner runner =
                        new JasonTestRunner(
                                new GeographicalTaxiEnvironment(runtime)
                        )
        ) {

            int result = runner.init(new String[]{
                    "src/test/resources/geographical_transportation_test.mas2j",
                    "--no-net"
            });

            assertEquals(0, result);

            runner.create();

            LocalAgArch taxi = runner.getAg("taxi");

            assertNotNull(taxi);

            taxi.getTS().getAg().getPL().add(
                    ASSyntax.parsePlan(
                            "-request_transportation(Id, P, D) " +
                                    "<- +test_request_discarded(Id)."
                    )
            );

            runner.start();

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            Literal availableStatus = ASSyntax.parseLiteral(
                    "taxi_state(available)"
            );

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            agentBelieves(taxi, initialPosition)
                                    && agentBelieves(taxi, availableStatus)
                    );

            RequestId requestId = new RequestId("request-1");

            GeographicalTransportationRequest request =
                    new GeographicalTransportationRequest(
                            requestId,
                            B,
                            C
                    );

            // Act
            assertTrue(
                    runtime.requestService()
                            .processRequest(request)
            );

            // Wait for movement towards pickup
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> runtime.taxi().isMoving());

            Movement pickupMovement = runtime.taxi()
                    .getActiveMovement()
                    .orElseThrow();

            assertEquals(A, pickupMovement.fromNodeId());
            assertEquals(B, pickupMovement.toNodeId());

            // Complete movement towards pickup
            runtime.clock().tick(
                    (pickupMovement.totalDistance() / TAXI_SPEED)
                            * 1.01
            );

            // Wait for autonomous pickup
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> runtime.taxi().hasPassenger());

            // Wait for movement towards destination
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> runtime.taxi().isMoving());

            Movement destinationMovement = runtime.taxi()
                    .getActiveMovement()
                    .orElseThrow();

            assertEquals(B, destinationMovement.fromNodeId());
            assertEquals(C, destinationMovement.toNodeId());

            assertTrue(runtime.taxi().hasPassenger());

            // Advance time halfway towards destination
            runtime.clock().tick(
                    (destinationMovement.totalDistance() / TAXI_SPEED)
                            * 0.5
            );

            assertTrue(runtime.taxi().hasPassenger());
            assertTrue(runtime.taxi().isMoving());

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

            // Assert autonomous request completion
            await()
                    .atMost(Duration.ofSeconds(5))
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
                    .atMost(Duration.ofSeconds(5))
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
                    .atMost(Duration.ofSeconds(5))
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
        try (
                SimulationRuntime runtime =
                        new SimulationBootstrap().initialize(
                                "/filtered_map.osm",
                                A,
                                TAXI_SPEED,
                                50
                        );

                JasonTestRunner runner =
                        new JasonTestRunner(
                                new GeographicalTaxiEnvironment(runtime)
                        )
        ) {

            int result = runner.init(new String[]{
                    "src/test/resources/geographical_transportation_test.mas2j",
                    "--no-net"
            });

            assertEquals(0, result);

            runner.create();

            LocalAgArch taxi = runner.getAg("taxi");

            assertNotNull(taxi);

            // Test-only observer for discarded requests
            taxi.getTS().getAg().getPL().add(
                    ASSyntax.parsePlan(
                            "-request_transportation(Id, P, D) " +
                                    "<- +test_request_discarded(Id)."
                    )
            );

            runner.start();

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            Literal availableStatus = ASSyntax.parseLiteral(
                    "taxi_state(available)"
            );

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            agentBelieves(taxi, initialPosition)
                                    && agentBelieves(taxi, availableStatus)
                    );

            GeographicalTransportationRequest firstRequest =
                    new GeographicalTransportationRequest(
                            new RequestId("request-1"),
                            B,
                            C
                    );

            assertTrue(
                    runtime.requestService()
                            .processRequest(firstRequest)
            );

            // Wait until the Taxi starts serving the first request
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> runtime.taxi().isMoving());

            Literal occupiedStatus = ASSyntax.parseLiteral(
                    "taxi_state(going_to_pickup)"
            );

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            agentBelieves(taxi, occupiedStatus)
                    );

            Movement originalMovement = runtime.taxi()
                    .getActiveMovement()
                    .orElseThrow();

            GeographicalTransportationRequest secondRequest =
                    new GeographicalTransportationRequest(
                            new RequestId("request-2"),
                            A,
                            B
                    );

            // Act
            assertTrue(
                    runtime.requestService()
                            .processRequest(secondRequest)
            );

            // Assert that the agent discards the second request
            Literal discardedRequest = ASSyntax.parseLiteral(
                    "test_request_discarded(\"request-2\")"
            );

            await()
                    .atMost(Duration.ofSeconds(5))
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

        try (
                SimulationRuntime runtime =
                        new SimulationBootstrap().initialize(
                                "/filtered_map.osm",
                                A,
                                TAXI_SPEED,
                                50
                        );

                JasonTestRunner runner =
                        new JasonTestRunner(
                                new GeographicalTaxiEnvironment(runtime)
                        )
        ) {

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

            int result = runner.init(new String[]{
                    "src/test/resources/geographical_transportation_test.mas2j",
                    "--no-net"
            });

            assertEquals(0, result);

            runner.create();

            LocalAgArch taxi = runner.getAg("taxi");

            assertNotNull(taxi);

            // Test-only observer for discarded requests
            taxi.getTS().getAg().getPL().add(
                    ASSyntax.parsePlan(
                            "-request_transportation(Id, P, D) " +
                                    "<- +test_request_discarded(Id)."
                    )
            );

            runner.start();

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            Literal availableStatus = ASSyntax.parseLiteral(
                    "taxi_state(available)"
            );

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            agentBelieves(taxi, initialPosition)
                                    && agentBelieves(taxi, availableStatus)
                    );

            GeographicalTransportationRequest request =
                    new GeographicalTransportationRequest(
                            new RequestId("request-1"),
                            B,
                            unreachableDestination
                    );

            // Act
            assertTrue(
                    runtime.requestService()
                            .processRequest(request)
            );

            // Assert that the unsuccessful request is discarded
            Literal discardedRequest = ASSyntax.parseLiteral(
                    "test_request_discarded(\"request-1\")"
            );

            await()
                    .atMost(Duration.ofSeconds(5))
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
                .atMost(Duration.ofSeconds(5))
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
        try (
                SimulationRuntime runtime =
                        new SimulationBootstrap().initialize(
                                "/filtered_map.osm",
                                A,
                                TAXI_SPEED,
                                50
                        );

                JasonTestRunner runner =
                        new JasonTestRunner(
                                new GeographicalTaxiEnvironment(runtime)
                        )
        ) {

            // Verify that the second journey is feasible
            List<Long> secondRoute = runtime.aStar()
                    .findPath(C, B);

            assertTrue(secondRoute.size() > 1);

            int result = runner.init(new String[]{
                    "src/test/resources/geographical_transportation_test.mas2j",
                    "--no-net"
            });

            assertEquals(0, result);

            runner.create();

            LocalAgArch taxi = runner.getAg("taxi");

            assertNotNull(taxi);

            runner.start();

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            Literal availableStatus = ASSyntax.parseLiteral(
                    "taxi_state(available)"
            );

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            agentBelieves(taxi, initialPosition)
                                    && agentBelieves(taxi, availableStatus)
                    );

            // First transportation request

            RequestId firstId = new RequestId("request-1");

            GeographicalTransportationRequest firstRequest =
                    new GeographicalTransportationRequest(
                            firstId,
                            B,
                            C
                    );

            assertTrue(
                    runtime.requestService()
                            .processRequest(firstRequest)
            );

            completeNextMovement(runtime, A, B, false);
            completeNextMovement(runtime, B, C, true);

            // Verify first request completion
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            runtime.taxi()
                                    .getLastCompletedRequestId()
                                    .equals(Optional.of(firstId))
                    );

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
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            agentBelieves(taxi, availableStatus)
                                    && agentBelieves(taxi, positionC)
                                    && !agentBelieves(taxi, firstRequestBelief)
                                    && !agentBelieves(taxi, currentRequest)
                    );

            // Second transportation request

            RequestId secondId = new RequestId("request-2");

            GeographicalTransportationRequest secondRequest =
                    new GeographicalTransportationRequest(
                            secondId,
                            C,
                            B
                    );

            assertTrue(
                    runtime.requestService()
                            .processRequest(secondRequest)
            );

            // The Taxi is already at the pickup location
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> runtime.taxi().hasPassenger());

            assertEquals(C, runtime.taxi().getCurrentNode());

            assertEquals(
                    Optional.of(secondRequest),
                    runtime.taxi().getCurrentRequest()
            );

            // Complete every road segment towards B
            for (int i = 0; i < secondRoute.size() - 1; i++) {

                completeNextMovement(
                        runtime,
                        secondRoute.get(i),
                        secondRoute.get(i + 1),
                        true
                );
            }

            // Verify second request completion
            await()
                    .atMost(Duration.ofSeconds(5))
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
                    .atMost(Duration.ofSeconds(5))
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

    private boolean agentBelieves(
            LocalAgArch agent,
            Literal belief
    ) {

        return agent.getTS()
                .getAg()
                .believes(belief, new Unifier());
    }
}