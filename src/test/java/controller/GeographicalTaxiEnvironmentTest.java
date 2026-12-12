package controller;


import bootstrap.SimulationBootstrap;
import bootstrap.SimulationRuntime;

import jason.asSyntax.ASSyntax;

import model.taxi.Movement;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GeographicalTaxiEnvironmentTest {

    private static final long A = 9168219141L;
    private static final long B = 2400707716L;

    private static final double TAXI_SPEED = 10.0;

    private SimulationRuntime runtime;
    private GeographicalTaxiEnvironment environment;

    @BeforeEach
    void setUp() throws Exception {

        runtime = new SimulationBootstrap().initialize(
                "/filtered_map.osm",
                A,
                TAXI_SPEED,
                50
        );

        environment = new GeographicalTaxiEnvironment(runtime);
    }

    @AfterEach
    void tearDown() {

        if (environment != null) {
            environment.stop();
        } else if (runtime != null) {
            runtime.close();
        }
    }

    @Test
    void shouldProvideInitialNodeAsPositionPercept() {

        assertPositionPercept(A);
    }

    @Test
    void shouldNotProvideTaxiPerceptsToUnrelatedAgent() {

        assertTrue(
                environment.getPercepts("unknown").isEmpty()
        );
    }

    @Test
    void shouldPreserveLastReachedNodeDuringMovement() {

        // Arrange
        assertTrue(
                runtime.movementService().startMovement(B)
        );

        Movement movement = runtime.taxi()
                .getActiveMovement()
                .orElseThrow();

        double travelTime =
                movement.totalDistance() / TAXI_SPEED;

        // Act
        runtime.clock().tick(travelTime * 0.5);

        // Assert
        assertTrue(runtime.taxi().isMoving());

        assertPositionPercept(A);
    }

    @Test
    void shouldUpdatePositionPerceptAfterArrival() {

        // Arrange
        assertTrue(
                runtime.movementService().startMovement(B)
        );

        Movement movement = runtime.taxi()
                .getActiveMovement()
                .orElseThrow();

        double travelTime =
                movement.totalDistance() / TAXI_SPEED;

        // Act
        runtime.clock().tick(travelTime * 1.01);

        // Assert
        assertFalse(runtime.taxi().isMoving());

        assertPositionPercept(B);
    }

    private void assertPositionPercept(long expectedNode) {

        assertEquals(
                List.of(
                        ASSyntax.createLiteral(
                                "position",
                                ASSyntax.createNumber(expectedNode)
                        )
                ),
                environment.getPercepts("taxi")
        );
    }
    @Test
    void shouldCloseSimulationRuntimeWhenEnvironmentStops() {

        // Act
        environment.stop();
        environment = null;

        // Assert
        assertThrows(
                IllegalStateException.class,
                runtime::start
        );
    }
}
