package integration.support;

import infra.controller.GeographicalTaxiEnvironment;
import static integration.support.SimulationTestDefaults.*;



import application.demand.DemandScheduleProvider;
import infra.bootstrap.SimulationBootstrap;
import infra.bootstrap.SimulationRuntime;
import jason.asSemantics.Unifier;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.infra.local.LocalAgArch;
import model.trip.TripRequest;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

public class JasonIntegrationFixture {

    public static final long A = 9168219141L;
    public static final long B = 2400707716L;
    public static final long C = 1455212850L;
    public static final double TAXI_SPEED = 10.0;
    public static final Duration AGENT_TIMEOUT = Duration.ofSeconds(5);

    public static final String TAXI_CONFIG =
            "src/test/resources/taxi_test.mas2j";

    public JasonIntegrationFixture() {
    }

    public static SimulationRuntime createRuntime()
            throws Exception {

        return createRuntime(EMPTY_DEMAND_PROVIDER);
    }

    public static SimulationRuntime createRuntime(
            DemandScheduleProvider demandProvider
    ) throws Exception {

        return new SimulationBootstrap().initialize(
                "/filtered_map.osm",
                A,
                TAXI_SPEED,
                50,
                DEFAULT_TIMER_DEADLINE,
                DEFAULT_FARE_POLICY,
                demandProvider
        );
    }

    public static JasonTestRunner createRunner(SimulationRuntime runtime) {
        return new JasonTestRunner(new GeographicalTaxiEnvironment(runtime));
    }

    public static LocalAgArch startAgent(JasonTestRunner runner, String configuration,
                                  String... plans) throws Exception {
        assertEquals(0, runner.init(new String[]{configuration, "--no-net"}));
        runner.create();

        LocalAgArch taxi = runner.getAg("taxi");
        assertNotNull(taxi);

        for (String plan : plans) {
            taxi.getTS().getAg().getPL().add(ASSyntax.parsePlan(plan));
        }

        runner.start();
        return taxi;
    }

    public static LocalAgArch startNavigationAgent(JasonTestRunner runner,
                                            String... plans) throws Exception {
        LocalAgArch taxi = startAgent(runner, TAXI_CONFIG, plans);
        Literal initialPosition = ASSyntax.createLiteral(
                "position", ASSyntax.createNumber(A));
        await().atMost(AGENT_TIMEOUT).until(() -> agentBelieves(taxi, initialPosition));
        return taxi;
    }

    public static boolean agentBelieves(LocalAgArch agent, Literal belief) {
        return agent.getTS().getAg().believes(belief, new Unifier());
    }

    public static void awaitRequestEstimates(
            LocalAgArch taxi,
            TripRequest... requests
    ) throws Exception {

        List<Literal> estimates = new ArrayList<>();

        for (TripRequest request : requests) {

            estimates.add(
                    ASSyntax.parseLiteral(
                            "request_estimate(\""
                                    + request.requestId().id()
                                    + "\", _, _)"
                    )
            );
        }

        await()
                .atMost(AGENT_TIMEOUT)
                .until(() ->
                        estimates.stream()
                                .allMatch(estimate ->
                                        agentBelieves(taxi, estimate)
                                )
                );
    }

    public static void assertHigherRevenueRate(
            SimulationRuntime runtime,
            TripRequest preferred,
            TripRequest alternative
    ) {

        long taxiNode = runtime.taxi().getCurrentNode();

        double preferredRate = expectedRevenueRate(
                runtime,
                taxiNode,
                preferred
        );

        double alternativeRate = expectedRevenueRate(
                runtime,
                taxiNode,
                alternative
        );

        assertTrue(
                preferredRate > alternativeRate,
                "The preferred request must have a higher revenue rate"
        );
    }

    private static double expectedRevenueRate(
            SimulationRuntime runtime,
            long taxiNode,
            TripRequest request
    ) {

        double approachDistance = routeDistance(
                runtime,
                taxiNode,
                request.pickupNodeId()
        );

        double paidDistance = routeDistance(
                runtime,
                request.pickupNodeId(),
                request.destinationNodeId()
        );

        long fare = DEFAULT_FARE_POLICY.calculateFare(
                paidDistance
        );

        double serviceTime =
                (approachDistance + paidDistance) / TAXI_SPEED;

        assertTrue(serviceTime > 0.0);

        return fare / serviceTime;
    }

    private static double routeDistance(
            SimulationRuntime runtime,
            long from,
            long to
    ) {

        List<Long> path = runtime.aStar().findPath(from, to);

        assertFalse(path.isEmpty());

        double distance = 0.0;

        for (int i = 0; i < path.size() - 1; i++) {

            distance += runtime.roadNetwork()
                    .findEdge(path.get(i), path.get(i + 1))
                    .orElseThrow()
                    .cost();
        }

        return distance;
    }


}
