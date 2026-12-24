package integration.agent;

import integration.support.JasonTestRunner;

import infra.bootstrap.SimulationRuntime;

import jason.asSemantics.Message;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.infra.local.LocalAgArch;

import model.taxi.Movement;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;


import static integration.support.JasonIntegrationFixture.*;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

class GeographicalTaxiNavigationTest {

    @Test
    void shouldCompleteNavigationGoalOnlyAfterArrival()
            throws Exception {

        try (SimulationRuntime runtime = createRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            LocalAgArch taxi = startNavigationAgent(
                    runner,
                    "+!test_navigation(Destination) <- "
                            + "!navigate_to(Destination); "
                            + "+navigation_completed(Destination)."
            );

            Literal completed = ASSyntax.createLiteral(
                    "navigation_completed",
                    ASSyntax.createNumber(B)
            );

            assignGoal(
                    taxi,
                    ASSyntax.createLiteral(
                            "test_navigation",
                            ASSyntax.createNumber(B)
                    )
            );

            completeSegment(runtime, taxi, A, B, completed);

            assertCompletedAt(runtime, taxi, B, completed);
        }
    }

    @Test
    void shouldCalculateRouteThroughInternalAction()
            throws Exception {

        try (SimulationRuntime runtime = createRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            LocalAgArch taxi = startNavigationAgent(
                    runner,
                    "+!test_find_path(Start, Destination) <- "
                            + "infra.navigation.find_path("
                            + "Start, Destination, Route); "
                            + "+calculated_route(Route)."
            );

            Literal expectedRoute = ASSyntax.parseLiteral(
                    "calculated_route(["
                            + A + "," + B + "," + C + "])"
            );

            assignGoal(
                    taxi,
                    ASSyntax.createLiteral(
                            "test_find_path",
                            ASSyntax.createNumber(A),
                            ASSyntax.createNumber(C)
                    )
            );

            assertCompletedAt(runtime, taxi, A, expectedRoute);
        }
    }

    @Test
    void shouldNavigateThroughIntermediateNodeWithoutCompletingGoal()
            throws Exception {

        try (SimulationRuntime runtime = createRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            LocalAgArch taxi = startNavigationAgent(
                    runner,
                    "+!test_navigation(Destination) <- "
                            + "!navigate_to(Destination); "
                            + "+navigation_completed(Destination)."
            );

            Literal completed = ASSyntax.createLiteral(
                    "navigation_completed",
                    ASSyntax.createNumber(C)
            );

            assignGoal(
                    taxi,
                    ASSyntax.createLiteral(
                            "test_navigation",
                            ASSyntax.createNumber(C)
                    )
            );

            // Complete first segment
            completeSegment(runtime, taxi, A, B, completed);

            assertEquals(B, runtime.taxi().getCurrentNode());
            assertFalse(agentBelieves(taxi, completed));

            // Complete second segment
            completeSegment(runtime, taxi, B, C, completed);

            assertCompletedAt(runtime, taxi, C, completed);
        }
    }

    @Test
    void shouldNavigateAutonomouslyToNonAdjacentDestinationWithinSingleTick()
            throws Exception {

        try (SimulationRuntime runtime = createRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            // Arrange
            assertTrue(
                    runtime.roadNetwork().findEdge(A, B).isPresent()
            );

            assertTrue(
                    runtime.roadNetwork().findEdge(B, C).isPresent()
            );

            assertTrue(
                    runtime.roadNetwork().findEdge(A, C).isEmpty()
            );

            LocalAgArch taxi = startNavigationAgent(
                    runner,
                    "+!test_navigate_to(Destination) <- "
                            + "!navigate_to(Destination); "
                            + "+navigation_completed(Destination)."
            );

            Literal completed = ASSyntax.createLiteral(
                    "navigation_completed",
                    ASSyntax.createNumber(C)
            );

            // Give the agent only the final destination
            assignGoal(
                    taxi,
                    ASSyntax.createLiteral(
                            "test_navigate_to",
                            ASSyntax.createNumber(C)
                    )
            );

            // Wait until the taxi initiates navigation
            await().atMost(AGENT_TIMEOUT).until(() ->
                    runtime.taxi()
                            .getActiveMovement()
                            .map(movement ->
                                    movement.fromNodeId() == A
                                            && movement.toNodeId() == B
                            )
                            .orElse(false)
            );

            assertFalse(agentBelieves(taxi, completed));

            // Act: provide enough simulated time to complete
            // the entire route in a single clock tick
            runtime.clock().tick(3600.0);

            // Assert
            assertEquals(C, runtime.taxi().getCurrentNode());
            assertFalse(runtime.taxi().isMoving());
            assertTrue(runtime.taxi().getActiveMovement().isEmpty());

            assertCompletedAt(runtime, taxi, C, completed);
        }
    }

    @ParameterizedTest
    @CsvSource({
            "9168219141, true",
            "250762010, false",
            "999, false"
    })
    void shouldHandleNavigationBoundaryCases(
            long destination,
            boolean expectedSuccess
    ) throws Exception {

        try (SimulationRuntime runtime = createRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            LocalAgArch taxi = startNavigationAgent(
                    runner,
                    "+!test_navigation(Destination) <- "
                            + "!navigate_to(Destination); "
                            + "+navigation_completed(Destination).",

                    "-!test_navigation(Destination) <- "
                            + "+navigation_failed(Destination)."
            );

            Literal completed = ASSyntax.createLiteral(
                    "navigation_completed",
                    ASSyntax.createNumber(destination)
            );

            Literal failed = ASSyntax.createLiteral(
                    "navigation_failed",
                    ASSyntax.createNumber(destination)
            );

            assignGoal(
                    taxi,
                    ASSyntax.createLiteral(
                            "test_navigation",
                            ASSyntax.createNumber(destination)
                    )
            );

            await().atMost(AGENT_TIMEOUT).until(() ->
                    agentBelieves(taxi, completed)
                            || agentBelieves(taxi, failed)
            );

            assertEquals(
                    expectedSuccess,
                    agentBelieves(taxi, completed)
            );

            assertEquals(
                    !expectedSuccess,
                    agentBelieves(taxi, failed)
            );

            assertEquals(A, runtime.taxi().getCurrentNode());
            assertFalse(runtime.taxi().isMoving());
        }
    }

    private void assignGoal(
            LocalAgArch taxi,
            Literal goal
    ) throws Exception {

        taxi.receiveMsg(
                new Message(
                        "achieve",
                        "test_runner",
                        "taxi",
                        goal
                )
        );
    }

    private void completeSegment(
            SimulationRuntime runtime,
            LocalAgArch taxi,
            long from,
            long to,
            Literal completed
    ) {

        await().atMost(AGENT_TIMEOUT).until(() ->
                runtime.taxi()
                        .getActiveMovement()
                        .map(movement ->
                                movement.fromNodeId() == from
                                        && movement.toNodeId() == to
                        )
                        .orElse(false)
        );

        Movement movement = runtime.taxi()
                .getActiveMovement()
                .orElseThrow();

        assertEquals(from, movement.fromNodeId());
        assertEquals(to, movement.toNodeId());
        assertEquals(from, runtime.taxi().getCurrentNode());

        double remainingDistance =
                movement.totalDistance()
                        - movement.distanceTravelled();

        double remainingTravelTime =
                remainingDistance / TAXI_SPEED;

        // Advance halfway through the remaining segment
        runtime.clock().tick(remainingTravelTime * 0.5);

        assertEquals(from, runtime.taxi().getCurrentNode());
        assertTrue(runtime.taxi().isMoving());

        assertEquals(
                to,
                runtime.taxi()
                        .getActiveMovement()
                        .orElseThrow()
                        .toNodeId()
        );

        // The agent must not report completion before arrival
        await()
                .during(Duration.ofMillis(500))
                .atMost(Duration.ofSeconds(2))
                .until(() -> !agentBelieves(taxi, completed));

        Movement remainingMovement = runtime.taxi()
                .getActiveMovement()
                .orElseThrow();

        double finalTravelTime =
                (remainingMovement.totalDistance()
                        - remainingMovement.distanceTravelled())
                        / TAXI_SPEED;

        // Complete the current segment
        runtime.clock().tick(Math.nextUp(finalTravelTime));

        assertEquals(to, runtime.taxi().getCurrentNode());
    }

    private void assertCompletedAt(
            SimulationRuntime runtime,
            LocalAgArch taxi,
            long destination,
            Literal completed
    ) {

        await().atMost(AGENT_TIMEOUT).until(() ->
                agentBelieves(taxi, completed)
        );

        assertEquals(destination, runtime.taxi().getCurrentNode());
        assertFalse(runtime.taxi().isMoving());
    }
}