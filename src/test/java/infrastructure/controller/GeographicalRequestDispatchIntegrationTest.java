package infrastructure.controller;



import infrastructure.bootstrap.SimulationRuntime;

import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.infra.local.BaseLocalMAS;
import jason.infra.local.LocalAgArch;

import model.request.GeographicalTransportationRequest;
import model.request.RequestId;

import org.junit.jupiter.api.Test;

import static infrastructure.controller.JasonIntegrationFixture.*;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

class GeographicalRequestDispatchIntegrationTest {

    @Test
    void shouldDeliverGeographicalRequestToTaxiAgent()
            throws Exception {

        // Arrange
        try (SimulationRuntime runtime = createRuntime();
             JasonTestRunner runner = createRunner(runtime)) {

            LocalAgArch taxi = startNavigationAgent(runner);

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
                    .atMost(AGENT_TIMEOUT)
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

}
