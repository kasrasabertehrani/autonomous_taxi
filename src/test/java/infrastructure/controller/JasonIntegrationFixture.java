package infrastructure.controller;



import infrastructure.bootstrap.SimulationBootstrap;
import infrastructure.bootstrap.SimulationRuntime;
import jason.asSemantics.Unifier;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.infra.local.LocalAgArch;

import java.time.Duration;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

final class JasonIntegrationFixture {

    static final long A = 9168219141L;
    static final long B = 2400707716L;
    static final long C = 1455212850L;
    static final double TAXI_SPEED = 10.0;
    static final Duration AGENT_TIMEOUT = Duration.ofSeconds(5);

    static final String NAVIGATION_CONFIG =
            "src/test/resources/geographical_navigation_test.mas2j";
    static final String TRANSPORTATION_CONFIG =
            "src/test/resources/geographical_transportation_test.mas2j";

    private JasonIntegrationFixture() {
    }

    static SimulationRuntime createRuntime() throws Exception {
        return new SimulationBootstrap().initialize(
                "/filtered_map.osm", A, TAXI_SPEED, 50);
    }

    static JasonTestRunner createRunner(SimulationRuntime runtime) {
        return new JasonTestRunner(new GeographicalTaxiEnvironment(runtime));
    }

    static LocalAgArch startAgent(JasonTestRunner runner, String configuration,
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

    static LocalAgArch startNavigationAgent(JasonTestRunner runner,
                                            String... plans) throws Exception {
        LocalAgArch taxi = startAgent(runner, NAVIGATION_CONFIG, plans);
        Literal initialPosition = ASSyntax.createLiteral(
                "position", ASSyntax.createNumber(A));
        await().atMost(AGENT_TIMEOUT).until(() -> agentBelieves(taxi, initialPosition));
        return taxi;
    }

    static boolean agentBelieves(LocalAgArch agent, Literal belief) {
        return agent.getTS().getAg().believes(belief, new Unifier());
    }
}
