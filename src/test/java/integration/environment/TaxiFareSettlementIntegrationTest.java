package integration.environment;

import infra.controller.GeographicalTaxiEnvironment;

import infra.bootstrap.SimulationBootstrap;
import infra.bootstrap.SimulationRuntime;

import jason.asSyntax.ASSyntax;

import model.network.Route;
import model.network.RouteSegment;
import model.demand.DemandSchedule;
import model.taxi.Taxi;
import model.trip.RequestId;
import model.trip.TripRequest;
import model.trip.fare.FarePolicy;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TaxiFareSettlementIntegrationTest {

    private static final long A = 9168219141L;
    private static final long B = 2400707716L;

    @Test
    void shouldSettleFareThroughEnvironment()
            throws Exception {

        // Arrange
        FarePolicy farePolicy =
                new FarePolicy(300L, 200L);

        try (SimulationRuntime runtime =
                     new SimulationBootstrap().initialize(
                             "/filtered_map.osm",
                             A,
                             10.0,
                             100L,
                             15.0,
                             farePolicy,
                             () -> new DemandSchedule(List.of())
                     )) {

            GeographicalTaxiEnvironment environment =
                    new GeographicalTaxiEnvironment(runtime);

            Taxi taxi = runtime.taxi();

            TripRequest request = TripRequest.direct(
                    new RequestId("request-1"),
                    A,
                    B
            );

            assertTrue(taxi.acceptRequest(request));

            assertTrue(environment.executeAction(
                    "taxi",
                    ASSyntax.createStructure("pickup")
            ));

            assertTrue(taxi.startRoute(
                    new Route(List.of(
                            new RouteSegment(A, B, 1000.0)
                    ))
            ));

            assertTrue(taxi.advanceMovement(100.0));

            assertEquals(0L, taxi.getEarnedIncomeCents());

            // Act
            boolean completed = environment.executeAction(
                    "taxi",
                    ASSyntax.createStructure("dropoff")
            );

            // Assert
            assertTrue(completed);
            assertTrue(taxi.isAvailable());

            assertEquals(500L, taxi.getEarnedIncomeCents());

            // Repeated drop-off must not credit income
            assertFalse(environment.executeAction(
                    "taxi",
                    ASSyntax.createStructure("dropoff")
            ));

            assertEquals(500L, taxi.getEarnedIncomeCents());
        }
    }
}