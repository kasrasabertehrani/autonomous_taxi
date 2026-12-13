package controller;

import bootstrap.SimulationBootstrap;
import bootstrap.SimulationRuntime;

import jason.asSemantics.Message;
import jason.asSemantics.Unifier;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.infra.local.LocalAgArch;

import model.taxi.Movement;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

class GeographicalTaxiNavigationTest {

    private static final long A = 9168219141L;
    private static final long B = 2400707716L;
    private static final long C = 1455212850L;

    private static final double TAXI_SPEED = 10.0;
    private static final Duration AGENT_TIMEOUT = Duration.ofSeconds(5);

    @Test
    void shouldCompleteNavigationGoalOnlyAfterArrival() throws Exception {
        try (SimulationRuntime runtime = createRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            LocalAgArch taxi = startAgent(runner,
                    "+!test_navigation(Destination) <- "
                            + "!travel_to_adjacent_node(Destination); "
                            + "+navigation_completed(Destination).");

            Literal completed = ASSyntax.createLiteral(
                    "navigation_completed", ASSyntax.createNumber(B));

            assignGoal(taxi, ASSyntax.createLiteral(
                    "test_navigation", ASSyntax.createNumber(B)));

            completeSegment(runtime, taxi, A, B, completed);
            assertCompletedAt(runtime, taxi, B, completed);
        }
    }

    @Test
    void shouldCalculateRouteThroughInternalAction() throws Exception {
        try (SimulationRuntime runtime = createRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            LocalAgArch taxi = startAgent(runner,
                    "+!test_find_path(Start, Destination) <- "
                            + "navigation.find_path(Start, Destination, Route); "
                            + "+calculated_route(Route).");

            Literal expectedRoute = ASSyntax.parseLiteral(
                    "calculated_route([" + A + "," + B + "," + C + "])");

            assignGoal(taxi, ASSyntax.createLiteral("test_find_path",
                    ASSyntax.createNumber(A), ASSyntax.createNumber(C)));

            assertCompletedAt(runtime, taxi, A, expectedRoute);
        }
    }

    @ParameterizedTest(name = "Follow route {0}")
    @MethodSource("routes")
    void shouldFollowRouteRecursively(List<Long> route, long destination)
            throws Exception {
        try (SimulationRuntime runtime = createRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            LocalAgArch taxi = startAgent(runner,
                    "+!test_follow_route(Route) <- "
                            + "!follow_route(Route); +route_completed.");

            Literal completed = ASSyntax.createLiteral("route_completed");
            String routeSource = route.stream()
                    .map(String::valueOf)
                    .collect(Collectors.joining(",", "[", "]"));

            assignGoal(taxi, ASSyntax.parseLiteral(
                    "test_follow_route(" + routeSource + ")"));

            long current = A;
            for (long next : route) {
                completeSegment(runtime, taxi, current, next, completed);
                current = next;
            }

            assertCompletedAt(runtime, taxi, destination, completed);
        }
    }

    private static Stream<Arguments> routes() {
        return Stream.of(
                Arguments.of(List.<Long>of(), A),
                Arguments.of(List.of(B), B),
                Arguments.of(List.of(B, C), C)
        );
    }

    @Test
    void shouldNavigateAutonomouslyToNonAdjacentDestination() throws Exception {
        try (SimulationRuntime runtime = createRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            assertTrue(runtime.roadNetwork().findEdge(A, B).isPresent());
            assertTrue(runtime.roadNetwork().findEdge(B, C).isPresent());
            assertTrue(runtime.roadNetwork().findEdge(A, C).isEmpty());

            LocalAgArch taxi = startAgent(runner,
                    "+!test_navigate_to(Destination) <- "
                            + "!navigate_to(Destination); "
                            + "+navigation_completed(Destination).");

            Literal completed = ASSyntax.createLiteral(
                    "navigation_completed", ASSyntax.createNumber(C));

            // Give the agent only the destination, not the route.
            assignGoal(taxi, ASSyntax.createLiteral(
                    "test_navigate_to", ASSyntax.createNumber(C)));

            completeSegment(runtime, taxi, A, B, completed);
            completeSegment(runtime, taxi, B, C, completed);

            assertCompletedAt(runtime, taxi, C, completed);
        }
    }

    @ParameterizedTest
    @CsvSource({
            "9168219141, true",
            "250762010, false",
            "999, false"
    })
    void shouldHandleNavigationBoundaryCases(long destination,
                                             boolean expectedSuccess)
            throws Exception {
        try (SimulationRuntime runtime = createRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            LocalAgArch taxi = startAgent(runner,
                    "+!test_navigation(Destination) <- "
                            + "!navigate_to(Destination); "
                            + "+navigation_completed(Destination).",
                    "-!test_navigation(Destination) <- "
                            + "+navigation_failed(Destination).");

            Literal completed = ASSyntax.createLiteral(
                    "navigation_completed", ASSyntax.createNumber(destination));
            Literal failed = ASSyntax.createLiteral(
                    "navigation_failed", ASSyntax.createNumber(destination));

            assignGoal(taxi, ASSyntax.createLiteral(
                    "test_navigation", ASSyntax.createNumber(destination)));

            await().atMost(AGENT_TIMEOUT).until(() ->
                    agentBelieves(taxi, completed) || agentBelieves(taxi, failed));

            assertEquals(expectedSuccess, agentBelieves(taxi, completed));
            assertEquals(!expectedSuccess, agentBelieves(taxi, failed));
            assertEquals(A, runtime.taxi().getCurrentNode());
            assertFalse(runtime.taxi().isMoving());
        }
    }

    private SimulationRuntime createRuntime() throws Exception {
        return new SimulationBootstrap().initialize(
                "/filtered_map.osm", A, TAXI_SPEED, 50);
    }

    private JasonTestRunner createRunner(SimulationRuntime runtime) {
        return new JasonTestRunner(new GeographicalTaxiEnvironment(runtime));
    }

    private LocalAgArch startAgent(JasonTestRunner runner, String... plans)
            throws Exception {
        assertEquals(0, runner.init(new String[]{
                "src/test/resources/geographical_navigation_test.mas2j", "--no-net"
        }));

        runner.create();
        LocalAgArch taxi = runner.getAg("taxi");
        assertNotNull(taxi);

        for (String plan : plans) {
            taxi.getTS().getAg().getPL().add(ASSyntax.parsePlan(plan));
        }

        runner.start();
        Literal initialPosition = ASSyntax.createLiteral(
                "position", ASSyntax.createNumber(A));
        await().atMost(AGENT_TIMEOUT).until(() -> agentBelieves(taxi, initialPosition));
        return taxi;
    }

    private void assignGoal(LocalAgArch taxi, Literal goal) throws Exception {
        taxi.receiveMsg(new Message("achieve", "test_runner", "taxi", goal));
    }

    private void completeSegment(SimulationRuntime runtime, LocalAgArch taxi,
                                 long from, long to, Literal completed) {
        await().atMost(AGENT_TIMEOUT).until(() -> runtime.taxi()
                .getActiveMovement()
                .map(movement -> movement.fromNodeId() == from
                        && movement.toNodeId() == to)
                .orElse(false));

        Movement movement = runtime.taxi().getActiveMovement().orElseThrow();
        assertEquals(from, movement.fromNodeId());
        assertEquals(to, movement.toNodeId());
        assertEquals(from, runtime.taxi().getCurrentNode());

        double travelTime = movement.totalDistance() / TAXI_SPEED;
        runtime.clock().tick(travelTime * 0.5);

        assertEquals(from, runtime.taxi().getCurrentNode());
        assertTrue(runtime.taxi().isMoving());
        assertEquals(to, runtime.taxi().getActiveMovement().orElseThrow().toNodeId());

        // The agent must not report goal completion before physical arrival.
        await().during(Duration.ofMillis(500)).atMost(Duration.ofSeconds(2))
                .until(() -> !agentBelieves(taxi, completed));

        runtime.clock().tick(travelTime * 0.51);
        assertEquals(to, runtime.taxi().getCurrentNode());
        // A subsequent movement may already have started asynchronously.
    }

    private void assertCompletedAt(SimulationRuntime runtime, LocalAgArch taxi,
                                   long destination, Literal completed) {
        await().atMost(AGENT_TIMEOUT).until(() -> agentBelieves(taxi, completed));
        assertEquals(destination, runtime.taxi().getCurrentNode());
        assertFalse(runtime.taxi().isMoving());
    }

    private boolean agentBelieves(LocalAgArch agent, Literal belief) {
        return agent.getTS().getAg().believes(belief, new Unifier());
    }
}
