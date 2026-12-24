package integration.environment;

import infra.controller.GeographicalTaxiEnvironment;

import infra.bootstrap.SimulationBootstrap;
import infra.bootstrap.SimulationRuntime;

import jason.asSyntax.ASSyntax;

import model.demand.DemandSchedule;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static integration.support.SimulationTestDefaults.DEFAULT_FARE_POLICY;
import static integration.support.SimulationTestDefaults.EMPTY_DEMAND_PROVIDER;
import static org.junit.jupiter.api.Assertions.*;

class SimulationTimerIntegrationTest {

    private static final String MAP_RESOURCE =
            "/filtered_map.osm";

    private static final long INITIAL_NODE =
            9168219141L;

    private static final double TAXI_SPEED = 10.0;

    private static final long TICK_INTERVAL = 100L;

    private static final double TIMER_DEADLINE = 10.0;

    private SimulationRuntime runtime;
    private GeographicalTaxiEnvironment environment;

    @BeforeEach
    void setUp() throws Exception {

        runtime = new SimulationBootstrap().initialize(
                MAP_RESOURCE,
                INITIAL_NODE,
                TAXI_SPEED,
                TICK_INTERVAL,
                TIMER_DEADLINE,
                DEFAULT_FARE_POLICY,
                EMPTY_DEMAND_PROVIDER
        );

        environment =
                new GeographicalTaxiEnvironment(runtime);
    }

    @AfterEach
    void tearDown() {

        if (runtime != null) {
            runtime.close();
        }
    }

    @Test
    void shouldInitializeTimerInReadyState() {

        assertTrue(runtime.timerService().isReady());
        assertFalse(runtime.timerService().isRunning());
        assertFalse(runtime.timerService().isCompleted());
        assertFalse(runtime.timerService().isClosed());
    }

    @Test
    void shouldStartTimerThroughEnvironment() {

        // Act
        boolean result = environment.executeAction(
                "taxi",
                ASSyntax.createStructure("start_timer")
        );

        // Assert
        assertTrue(result);
        assertTrue(runtime.timerService().isRunning());
        assertFalse(runtime.timerService().isReady());
    }

    @Test
    void shouldRejectStartingAlreadyRunningTimer() {

        // Arrange
        assertTrue(environment.executeAction(
                "taxi",
                ASSyntax.createStructure("start_timer")
        ));

        // Act
        boolean result = environment.executeAction(
                "taxi",
                ASSyntax.createStructure("start_timer")
        );

        // Assert
        assertFalse(result);
        assertTrue(runtime.timerService().isRunning());
    }

    @Test
    void shouldNotAdvanceTimerBeforeAgentStartsIt() {

        // Act
        runtime.clock().tick(20.0);

        // Assert
        assertTrue(runtime.timerService().isReady());
        assertFalse(runtime.timerService().isCompleted());
    }

    @Test
    void shouldCompleteTimerAtConfiguredDeadline() {

        // Arrange
        assertTrue(environment.executeAction(
                "taxi",
                ASSyntax.createStructure("start_timer")
        ));

        // Advance before the configured deadline
        runtime.clock().tick(9.0);

        assertTrue(runtime.timerService().isRunning());
        assertFalse(runtime.timerService().isCompleted());

        // Reach the configured deadline
        runtime.clock().tick(1.0);

        assertTrue(runtime.timerService().isCompleted());
        assertFalse(runtime.timerService().isRunning());
    }

    @Test
    void shouldSupportDifferentDeadlineWithDemandProvider()
            throws Exception {

        // Arrange
        try (SimulationRuntime anotherRuntime =
                     new SimulationBootstrap().initialize(
                             MAP_RESOURCE,
                             INITIAL_NODE,
                             TAXI_SPEED,
                             TICK_INTERVAL,
                             20.0,
                             DEFAULT_FARE_POLICY,
                             () -> new DemandSchedule(List.of())
                     )) {

            assertTrue(
                    anotherRuntime.timerService().startTimer()
            );

            // Advance beyond the original deadline
            anotherRuntime.clock().tick(10.0);

            assertTrue(
                    anotherRuntime.timerService().isRunning()
            );

            // Reach the new deadline
            anotherRuntime.clock().tick(10.0);

            assertTrue(
                    anotherRuntime.timerService().isCompleted()
            );

            // Original runtime remains independent
            assertTrue(runtime.timerService().isReady());
        }
    }

    @Test
    void shouldResetCompletedTimerThroughEnvironment() {

        // Arrange
        assertTrue(environment.executeAction(
                "taxi",
                ASSyntax.createStructure("start_timer")
        ));

        runtime.clock().tick(TIMER_DEADLINE);

        assertTrue(runtime.timerService().isCompleted());

        // Act
        boolean result = environment.executeAction(
                "taxi",
                ASSyntax.createStructure("reset_timer")
        );

        // Assert
        assertTrue(result);
        assertTrue(runtime.timerService().isReady());
        assertFalse(runtime.timerService().isCompleted());
        assertFalse(runtime.timerService().isRunning());
    }

    @Test
    void shouldRejectStartingCompletedTimerWithoutReset() {

        // Arrange
        assertTrue(environment.executeAction(
                "taxi",
                ASSyntax.createStructure("start_timer")
        ));

        runtime.clock().tick(TIMER_DEADLINE);

        // Act
        boolean result = environment.executeAction(
                "taxi",
                ASSyntax.createStructure("start_timer")
        );

        // Assert
        assertFalse(result);
        assertTrue(runtime.timerService().isCompleted());
    }

    @Test
    void shouldSupportConsecutiveTimerCyclesThroughEnvironment() {

        // First collection cycle
        assertTrue(environment.executeAction(
                "taxi",
                ASSyntax.createStructure("start_timer")
        ));

        runtime.clock().tick(TIMER_DEADLINE);

        assertTrue(runtime.timerService().isCompleted());

        // Simulate time passing while serving a customer
        runtime.clock().tick(100.0);

        assertTrue(runtime.timerService().isCompleted());

        // Reset timer after completing the journey
        assertTrue(environment.executeAction(
                "taxi",
                ASSyntax.createStructure("reset_timer")
        ));

        assertTrue(runtime.timerService().isReady());

        // Wait for another request
        runtime.clock().tick(20.0);

        assertTrue(runtime.timerService().isReady());

        // Second collection cycle
        assertTrue(environment.executeAction(
                "taxi",
                ASSyntax.createStructure("start_timer")
        ));

        runtime.clock().tick(5.0);

        assertTrue(runtime.timerService().isRunning());

        runtime.clock().tick(5.0);

        assertTrue(runtime.timerService().isCompleted());
    }

    @Test
    void shouldRejectStartTimerActionWithArguments() {

        // Act
        boolean result = environment.executeAction(
                "taxi",
                ASSyntax.createStructure(
                        "start_timer",
                        ASSyntax.createNumber(5.0)
                )
        );

        // Assert
        assertFalse(result);
        assertTrue(runtime.timerService().isReady());
    }

    @Test
    void shouldRejectResetTimerActionWithArguments() {

        // Arrange
        assertTrue(environment.executeAction(
                "taxi",
                ASSyntax.createStructure("start_timer")
        ));

        // Act
        boolean result = environment.executeAction(
                "taxi",
                ASSyntax.createStructure(
                        "reset_timer",
                        ASSyntax.createNumber(5.0)
                )
        );

        // Assert
        assertFalse(result);
        assertTrue(runtime.timerService().isRunning());
    }

    @Test
    void shouldRejectTimerActionsFromOtherAgents() {

        // Attempt to start the timer
        assertFalse(environment.executeAction(
                "other_agent",
                ASSyntax.createStructure("start_timer")
        ));

        assertTrue(runtime.timerService().isReady());

        // Taxi starts the timer
        assertTrue(environment.executeAction(
                "taxi",
                ASSyntax.createStructure("start_timer")
        ));

        // Attempt to reset from another agent
        assertFalse(environment.executeAction(
                "other_agent",
                ASSyntax.createStructure("reset_timer")
        ));

        assertTrue(runtime.timerService().isRunning());
    }
}