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
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

class GeographicalTaxiNavigationTest {

    private static final long A = 9168219141L;
    private static final long B = 2400707716L;
    private static final long C = 1455212850L;

    private static final double TAXI_SPEED = 10.0;

    @Test
    void shouldCompleteNavigationGoalOnlyAfterArrival()
            throws Exception {

        // Arrange
        try (SimulationRuntime runtime =
                     new SimulationBootstrap().initialize(
                             "/filtered_map.osm",
                             A,
                             TAXI_SPEED,
                             50
                     );

             JasonTestRunner runner =
                     new JasonTestRunner(
                             new GeographicalTaxiEnvironment(runtime)
                     )) {

            int result = runner.init(new String[]{
                    "src/test/resources/geographical_navigation_test.mas2j",
                    "--no-net"
            });

            assertEquals(0, result);

            runner.create();

            LocalAgArch taxi = runner.getAg("taxi");

            assertNotNull(taxi);

            // Add a test-specific plan
            taxi.getTS().getAg().getPL().add(
                    ASSyntax.parsePlan(
                            "+!test_navigation(Destination) <- "
                                    + "!travel_to_adjacent_node(Destination); "
                                    + "+navigation_completed(Destination)."
                    )
            );

            runner.start();

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            Literal completed = ASSyntax.createLiteral(
                    "navigation_completed",
                    ASSyntax.createNumber(B)
            );

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> agentBelieves(
                            taxi, initialPosition
                    ));

            // Act: assign the navigation goal
            Literal goal = ASSyntax.createLiteral(
                    "test_navigation",
                    ASSyntax.createNumber(B)
            );

            taxi.receiveMsg(
                    new Message(
                            "achieve",
                            "test_runner",
                            "taxi",
                            goal
                    )
            );

            // Assert: agent initiates physical movement
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> runtime.taxi().isMoving());

            Movement movement = runtime.taxi()
                    .getActiveMovement()
                    .orElseThrow();

            assertEquals(A, movement.fromNodeId());
            assertEquals(B, movement.toNodeId());

            double travelTime =
                    movement.totalDistance() / TAXI_SPEED;

            // Act: advance halfway
            runtime.clock().tick(travelTime * 0.5);

            // Assert: navigation is not completed
            assertEquals(A, runtime.taxi().getCurrentNode());

            await()
                    .during(Duration.ofMillis(500))
                    .atMost(Duration.ofSeconds(2))
                    .until(() -> !agentBelieves(taxi, completed));

            // Act: complete physical movement
            runtime.clock().tick(travelTime * 0.51);

            // Assert: the agent resumes its intention
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> agentBelieves(taxi, completed));

            assertEquals(B, runtime.taxi().getCurrentNode());
            assertFalse(runtime.taxi().isMoving());
        }
    }

    @Test
    void shouldExecuteConsecutiveMovementsAutonomously()
            throws Exception {

        // Arrange
        try (SimulationRuntime runtime =
                     new SimulationBootstrap().initialize(
                             "/filtered_map.osm",
                             A,
                             TAXI_SPEED,
                             50
                     );

             JasonTestRunner runner =
                     new JasonTestRunner(
                             new GeographicalTaxiEnvironment(runtime)
                     )) {

            int result = runner.init(new String[]{
                    "src/test/resources/geographical_navigation_test.mas2j",
                    "--no-net"
            });

            assertEquals(0, result);

            runner.create();

            LocalAgArch taxi = runner.getAg("taxi");

            assertNotNull(taxi);

            assertTrue(runtime.roadNetwork()
                    .findEdge(A, B).isPresent());

            assertTrue(runtime.roadNetwork()
                    .findEdge(B, C).isPresent());

            // Introduce a test-specific transportation plan
            taxi.getTS().getAg().getPL().add(
                    ASSyntax.parsePlan(
                            "+!test_route(First, Second) <- "
                                    + "!travel_to_adjacent_node(First); "
                                    + "!travel_to_adjacent_node(Second); "
                                    + "+route_completed(Second)."
                    )
            );

            runner.start();

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            Literal completed = ASSyntax.createLiteral(
                    "route_completed",
                    ASSyntax.createNumber(C)
            );

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> agentBelieves(
                            taxi, initialPosition
                    ));

            // Act: assign the route
            Literal goal = ASSyntax.createLiteral(
                    "test_route",
                    ASSyntax.createNumber(B),
                    ASSyntax.createNumber(C)
            );

            taxi.receiveMsg(
                    new Message(
                            "achieve",
                            "test_runner",
                            "taxi",
                            goal
                    )
            );

            // Assert: first movement starts
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> runtime.taxi().isMoving());

            Movement firstMovement = runtime.taxi()
                    .getActiveMovement()
                    .orElseThrow();

            assertEquals(A, firstMovement.fromNodeId());
            assertEquals(B, firstMovement.toNodeId());

            double firstTravelTime =
                    firstMovement.totalDistance() / TAXI_SPEED;

            // Act: advance halfway towards B
            runtime.clock().tick(firstTravelTime * 0.5);

            // Assert: first movement is still active
            assertEquals(A, runtime.taxi().getCurrentNode());

            assertEquals(
                    B,
                    runtime.taxi().getActiveMovement()
                            .orElseThrow()
                            .toNodeId()
            );

            assertFalse(agentBelieves(taxi, completed));

            // Act: arrive at B
            runtime.clock().tick(firstTravelTime * 0.51);

            // Assert: agent autonomously starts second movement
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> runtime.taxi()
                            .getActiveMovement()
                            .map(movement ->
                                    movement.fromNodeId() == B
                                            && movement.toNodeId() == C)
                            .orElse(false));

            assertEquals(B, runtime.taxi().getCurrentNode());

            Movement secondMovement = runtime.taxi()
                    .getActiveMovement()
                    .orElseThrow();

            double secondTravelTime =
                    secondMovement.totalDistance() / TAXI_SPEED;

            assertFalse(agentBelieves(taxi, completed));

            // Act: complete second movement
            runtime.clock().tick(secondTravelTime * 1.01);

            // Assert: entire route is completed
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> agentBelieves(taxi, completed));

            assertEquals(C, runtime.taxi().getCurrentNode());
            assertFalse(runtime.taxi().isMoving());
        }
    }

    @Test
    void shouldCalculateRouteThroughInternalAction()
            throws Exception {

        // Arrange
        try (SimulationRuntime runtime =
                     new SimulationBootstrap().initialize(
                             "/filtered_map.osm",
                             A,
                             TAXI_SPEED,
                             50
                     );

             JasonTestRunner runner =
                     new JasonTestRunner(
                             new GeographicalTaxiEnvironment(runtime)
                     )) {

            int result = runner.init(new String[]{
                    "src/test/resources/geographical_navigation_test.mas2j",
                    "--no-net"
            });

            assertEquals(0, result);

            runner.create();

            LocalAgArch taxi = runner.getAg("taxi");

            assertNotNull(taxi);

            taxi.getTS().getAg().getPL().add(
                    ASSyntax.parsePlan(
                            "+!test_find_path(Start, Destination) <- "
                                    + "navigation.find_path(Start, Destination, Route); "
                                    + "+calculated_route(Route)."
                    )
            );

            runner.start();

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> agentBelieves(
                            taxi, initialPosition
                    ));

            Literal goal = ASSyntax.createLiteral(
                    "test_find_path",
                    ASSyntax.createNumber(A),
                    ASSyntax.createNumber(C)
            );

            Literal expectedRoute = ASSyntax.parseLiteral(
                    "calculated_route([" + A + "," + B + "," + C + "])"
            );

            // Act
            taxi.receiveMsg(
                    new Message(
                            "achieve",
                            "test_runner",
                            "taxi",
                            goal
                    )
            );

            // Assert
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> agentBelieves(
                            taxi, expectedRoute
                    ));

            assertEquals(A, runtime.taxi().getCurrentNode());
            assertFalse(runtime.taxi().isMoving());
        }
    }
    @Test
    void shouldFollowRouteRecursively() throws Exception {

        // Arrange
        try (SimulationRuntime runtime =
                     new SimulationBootstrap().initialize(
                             "/filtered_map.osm",
                             A,
                             TAXI_SPEED,
                             50
                     );

             JasonTestRunner runner =
                     new JasonTestRunner(
                             new GeographicalTaxiEnvironment(runtime)
                     )) {

            int result = runner.init(new String[]{
                    "src/test/resources/geographical_navigation_test.mas2j",
                    "--no-net"
            });

            assertEquals(0, result);

            runner.create();

            LocalAgArch taxi = runner.getAg("taxi");

            assertNotNull(taxi);

            taxi.getTS().getAg().getPL().add(
                    ASSyntax.parsePlan(
                            "+!test_follow_route(Route) <- "
                                    + "!follow_route(Route); "
                                    + "+route_completed."
                    )
            );

            runner.start();

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            Literal completed =
                    ASSyntax.createLiteral("route_completed");

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> agentBelieves(
                            taxi, initialPosition
                    ));

            // Act: assign the route
            Literal goal = ASSyntax.parseLiteral(
                    "test_follow_route([" + B + "," + C + "])"
            );

            taxi.receiveMsg(
                    new Message(
                            "achieve",
                            "test_runner",
                            "taxi",
                            goal
                    )
            );

            // Assert: first movement begins
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> runtime.taxi().isMoving());

            Movement firstMovement = runtime.taxi()
                    .getActiveMovement()
                    .orElseThrow();

            assertEquals(A, firstMovement.fromNodeId());
            assertEquals(B, firstMovement.toNodeId());

            double firstTravelTime =
                    firstMovement.totalDistance() / TAXI_SPEED;

            // Act: advance halfway towards B
            runtime.clock().tick(firstTravelTime * 0.5);

            // Assert: taxi has not completed the route
            assertEquals(A, runtime.taxi().getCurrentNode());

            await()
                    .during(Duration.ofMillis(500))
                    .atMost(Duration.ofSeconds(2))
                    .until(() -> !agentBelieves(taxi, completed));

            // Act: arrive at B
            runtime.clock().tick(firstTravelTime * 0.51);

            // Assert: recursive plan initiates second movement
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> runtime.taxi()
                            .getActiveMovement()
                            .map(movement ->
                                    movement.fromNodeId() == B
                                            && movement.toNodeId() == C)
                            .orElse(false));

            Movement secondMovement = runtime.taxi()
                    .getActiveMovement()
                    .orElseThrow();

            double secondTravelTime =
                    secondMovement.totalDistance() / TAXI_SPEED;

            // Assert: route remains incomplete
            assertEquals(B, runtime.taxi().getCurrentNode());

            await()
                    .during(Duration.ofMillis(500))
                    .atMost(Duration.ofSeconds(2))
                    .until(() -> !agentBelieves(taxi, completed));

            // Act: arrive at C
            runtime.clock().tick(secondTravelTime * 1.01);

            // Assert: route completed
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> agentBelieves(taxi, completed));

            assertEquals(C, runtime.taxi().getCurrentNode());
            assertFalse(runtime.taxi().isMoving());
        }
    }

    @Test
    void shouldCompleteEmptyRouteWithoutMoving()
            throws Exception {

        // Arrange
        try (SimulationRuntime runtime =
                     new SimulationBootstrap().initialize(
                             "/filtered_map.osm",
                             A,
                             TAXI_SPEED,
                             50
                     );

             JasonTestRunner runner =
                     new JasonTestRunner(
                             new GeographicalTaxiEnvironment(runtime)
                     )) {

            int result = runner.init(new String[]{
                    "src/test/resources/geographical_navigation_test.mas2j",
                    "--no-net"
            });

            assertEquals(0, result);

            runner.create();

            LocalAgArch taxi = runner.getAg("taxi");

            assertNotNull(taxi);

            taxi.getTS().getAg().getPL().add(
                    ASSyntax.parsePlan(
                            "+!test_follow_route(Route) <- "
                                    + "!follow_route(Route); "
                                    + "+route_completed."
                    )
            );

            runner.start();

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            Literal completed =
                    ASSyntax.createLiteral("route_completed");

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> agentBelieves(
                            taxi, initialPosition
                    ));

            // Act
            Literal goal = ASSyntax.parseLiteral(
                    "test_follow_route([])"
            );

            taxi.receiveMsg(
                    new Message(
                            "achieve",
                            "test_runner",
                            "taxi",
                            goal
                    )
            );

            // Assert
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> agentBelieves(taxi, completed));

            assertEquals(A, runtime.taxi().getCurrentNode());
            assertFalse(runtime.taxi().isMoving());
        }
    }

    @Test
    void shouldCompleteSingleNodeRouteAfterArrival()
            throws Exception {

        // Arrange
        try (SimulationRuntime runtime =
                     new SimulationBootstrap().initialize(
                             "/filtered_map.osm",
                             A,
                             TAXI_SPEED,
                             50
                     );

             JasonTestRunner runner =
                     new JasonTestRunner(
                             new GeographicalTaxiEnvironment(runtime)
                     )) {

            int result = runner.init(new String[]{
                    "src/test/resources/geographical_navigation_test.mas2j",
                    "--no-net"
            });

            assertEquals(0, result);

            runner.create();

            LocalAgArch taxi = runner.getAg("taxi");

            assertNotNull(taxi);

            taxi.getTS().getAg().getPL().add(
                    ASSyntax.parsePlan(
                            "+!test_follow_route(Route) <- "
                                    + "!follow_route(Route); "
                                    + "+route_completed."
                    )
            );

            runner.start();

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            Literal completed =
                    ASSyntax.createLiteral("route_completed");

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> agentBelieves(
                            taxi, initialPosition
                    ));

            // Act
            Literal goal = ASSyntax.parseLiteral(
                    "test_follow_route([" + B + "])"
            );

            taxi.receiveMsg(
                    new Message(
                            "achieve",
                            "test_runner",
                            "taxi",
                            goal
                    )
            );

            // Assert: movement starts
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> runtime.taxi().isMoving());

            Movement movement = runtime.taxi()
                    .getActiveMovement()
                    .orElseThrow();

            assertEquals(A, movement.fromNodeId());
            assertEquals(B, movement.toNodeId());

            double travelTime =
                    movement.totalDistance() / TAXI_SPEED;

            // Verify that the route remains incomplete
            // while the taxi is travelling
            await()
                    .during(Duration.ofMillis(500))
                    .atMost(Duration.ofSeconds(2))
                    .until(() -> !agentBelieves(taxi, completed));

            // Act: complete movement
            runtime.clock().tick(travelTime * 1.01);

            // Assert
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> agentBelieves(taxi, completed));

            assertEquals(B, runtime.taxi().getCurrentNode());
            assertFalse(runtime.taxi().isMoving());
        }
    }

    @Test
    void shouldNavigateAutonomouslyToNonAdjacentDestination()
            throws Exception {

        // Arrange
        try (SimulationRuntime runtime =
                     new SimulationBootstrap().initialize(
                             "/filtered_map.osm",
                             A,
                             TAXI_SPEED,
                             50
                     );

             JasonTestRunner runner =
                     new JasonTestRunner(
                             new GeographicalTaxiEnvironment(runtime)
                     )) {

            int result = runner.init(new String[]{
                    "src/test/resources/geographical_navigation_test.mas2j",
                    "--no-net"
            });

            assertEquals(0, result);

            runner.create();

            LocalAgArch taxi = runner.getAg("taxi");

            assertNotNull(taxi);

            assertTrue(
                    runtime.roadNetwork()
                            .findEdge(A, C)
                            .isEmpty()
            );

            taxi.getTS().getAg().getPL().add(
                    ASSyntax.parsePlan(
                            "+!test_navigate_to(Destination) <- "
                                    + "!navigate_to(Destination); "
                                    + "+navigation_completed(Destination)."
                    )
            );

            runner.start();

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            Literal completed = ASSyntax.createLiteral(
                    "navigation_completed",
                    ASSyntax.createNumber(C)
            );

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> agentBelieves(
                            taxi, initialPosition
                    ));

            // Act: provide only the final destination
            Literal goal = ASSyntax.createLiteral(
                    "test_navigate_to",
                    ASSyntax.createNumber(C)
            );

            taxi.receiveMsg(
                    new Message(
                            "achieve",
                            "test_runner",
                            "taxi",
                            goal
                    )
            );

            // Assert: agent independently starts
            // travelling towards B
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> runtime.taxi().isMoving());

            Movement firstMovement = runtime.taxi()
                    .getActiveMovement()
                    .orElseThrow();

            assertEquals(A, firstMovement.fromNodeId());
            assertEquals(B, firstMovement.toNodeId());

            double firstTravelTime =
                    firstMovement.totalDistance() / TAXI_SPEED;

            // Verify that navigation remains incomplete
            await()
                    .during(Duration.ofMillis(500))
                    .atMost(Duration.ofSeconds(2))
                    .until(() -> !agentBelieves(taxi, completed));

            // Act: complete first movement
            runtime.clock().tick(firstTravelTime * 1.01);

            // Assert: agent autonomously starts
            // travelling towards C
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> runtime.taxi()
                            .getActiveMovement()
                            .map(movement ->
                                    movement.fromNodeId() == B
                                            && movement.toNodeId() == C)
                            .orElse(false));

            assertEquals(B, runtime.taxi().getCurrentNode());

            Movement secondMovement = runtime.taxi()
                    .getActiveMovement()
                    .orElseThrow();

            double secondTravelTime =
                    secondMovement.totalDistance() / TAXI_SPEED;

            await()
                    .during(Duration.ofMillis(500))
                    .atMost(Duration.ofSeconds(2))
                    .until(() -> !agentBelieves(taxi, completed));

            // Act: complete second movement
            runtime.clock().tick(secondTravelTime * 1.01);

            // Assert: navigation goal succeeds
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> agentBelieves(taxi, completed));

            assertEquals(C, runtime.taxi().getCurrentNode());
            assertFalse(runtime.taxi().isMoving());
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

        // Arrange
        try (SimulationRuntime runtime =
                     new SimulationBootstrap().initialize(
                             "/filtered_map.osm",
                             A,
                             TAXI_SPEED,
                             50
                     );

             JasonTestRunner runner =
                     new JasonTestRunner(
                             new GeographicalTaxiEnvironment(runtime)
                     )) {

            int result = runner.init(new String[]{
                    "src/test/resources/geographical_navigation_test.mas2j",
                    "--no-net"
            });

            assertEquals(0, result);

            runner.create();

            LocalAgArch taxi = runner.getAg("taxi");

            assertNotNull(taxi);

            // Successful navigation observer
            taxi.getTS().getAg().getPL().add(
                    ASSyntax.parsePlan(
                            "+!test_navigation(Destination) <- "
                                    + "!navigate_to(Destination); "
                                    + "+navigation_completed(Destination)."
                    )
            );

            // Failed navigation observer
            taxi.getTS().getAg().getPL().add(
                    ASSyntax.parsePlan(
                            "-!test_navigation(Destination) <- "
                                    + "+navigation_failed(Destination)."
                    )
            );

            runner.start();

            Literal initialPosition = ASSyntax.createLiteral(
                    "position",
                    ASSyntax.createNumber(A)
            );

            Literal completed = ASSyntax.createLiteral(
                    "navigation_completed",
                    ASSyntax.createNumber(destination)
            );

            Literal failed = ASSyntax.createLiteral(
                    "navigation_failed",
                    ASSyntax.createNumber(destination)
            );

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> agentBelieves(
                            taxi, initialPosition
                    ));

            // Act
            Literal goal = ASSyntax.createLiteral(
                    "test_navigation",
                    ASSyntax.createNumber(destination)
            );

            taxi.receiveMsg(
                    new Message(
                            "achieve",
                            "test_runner",
                            "taxi",
                            goal
                    )
            );

            // Assert: wait for a definitive outcome
            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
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

    private boolean agentBelieves(
            LocalAgArch agent,
            Literal belief
    ) {

        return agent.getTS()
                .getAg()
                .believes(belief, new Unifier());
    }
}
