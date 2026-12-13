package controller;



import bootstrap.SimulationBootstrap;
import bootstrap.SimulationRuntime;

import jason.asSemantics.Unifier;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.infra.local.BaseLocalMAS;
import jason.infra.local.LocalAgArch;

import model.request.GeographicalTransportationRequest;
import model.request.RequestId;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

class GeographicalRequestDispatchIntegrationTest {

    private static final long A = 9168219141L;
    private static final long B = 2400707716L;
    private static final long C = 1455212850L;

    private static final double TAXI_SPEED = 10.0;

    @Test
    void shouldDeliverGeographicalRequestToTaxiAgent()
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
                    "src/test/resources/geographical_navigation_test.mas2j",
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

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            agentBelieves(taxi, initialPosition)
                    );

            assertSame(runner, BaseLocalMAS.getRunner());

            GeographicalTransportationRequest request =
                    new GeographicalTransportationRequest(
                            new RequestId("request-1"),
                            B,
                            C
                    );

            Literal expectedBelief = ASSyntax.parseLiteral(
                    "request_transportation(" +
                            "\"request-1\"," +
                            B + "," +
                            C +
                            ")[source(taxi_service)]"
            );

            assertFalse(
                    agentBelieves(taxi, expectedBelief)
            );

            // Act
            boolean dispatched = runtime.requestService()
                    .processRequest(request);

            // Assert
            assertTrue(dispatched);

            await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() ->
                            agentBelieves(taxi, expectedBelief)
                    );

            // Verify that dispatching did not accept the request
            assertTrue(runtime.taxi().isAvailable());
            assertTrue(runtime.taxi().getCurrentRequest().isEmpty());
            assertFalse(runtime.taxi().hasPassenger());
            assertFalse(runtime.taxi().isMoving());
            assertEquals(A, runtime.taxi().getCurrentNode());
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
