package infra.bootstrap;



import application.clock.SimulationTimerService;
import application.fare.TaxiFareSettlementService;
import application.request.GeographicalTaxiRequestService;
import application.clock.SimulationClock;
import application.movement.TaxiMovementService;

import infra.scheduler.SimulationScheduler;
import infra.view.SimulationWindow;

import model.network.AStar;
import model.network.RoadNetwork;
import model.taxi.Taxi;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SimulationRuntimeTest {

    private SimulationScheduler scheduler;
    private SimulationWindow window;

    @BeforeEach
    void setUp() {

        scheduler = mock(SimulationScheduler.class);

        window = mock(SimulationWindow.class);
    }

    @Test
    void shouldStartHeadlessSimulation() {

        // Arrange
        SimulationRuntime runtime =
                createRuntime(Optional.empty());

        // Act
        runtime.start();

        // Assert
        verify(scheduler).start();

        runtime.close();
    }

    @Test
    void shouldShowWindowBeforeStartingScheduler() {

        // Arrange
        SimulationRuntime runtime =
                createRuntime(Optional.of(window));

        // Act
        runtime.start();

        // Assert
        InOrder order = inOrder(window, scheduler);

        order.verify(window).show();
        order.verify(scheduler).start();

        runtime.close();
    }

    @Test
    void shouldStopSchedulerBeforeClosingWindow() {

        // Arrange
        SimulationRuntime runtime =
                createRuntime(Optional.of(window));

        runtime.start();

        // Act
        runtime.close();

        // Assert
        InOrder order = inOrder(scheduler, window);

        order.verify(scheduler).close();
        order.verify(window).close();
    }

    @Test
    void shouldRejectStartingSimulationTwice() {

        // Arrange
        SimulationRuntime runtime =
                createRuntime(Optional.of(window));

        runtime.start();

        // Act & Assert
        assertThrows(
                IllegalStateException.class,
                runtime::start
        );

        verify(scheduler, times(1)).start();
        verify(window, times(1)).show();

        runtime.close();
    }

    @Test
    void shouldRejectStartingClosedSimulation() {

        // Arrange
        SimulationRuntime runtime =
                createRuntime(Optional.of(window));

        runtime.close();

        // Act & Assert
        assertThrows(
                IllegalStateException.class,
                runtime::start
        );

        verify(scheduler, never()).start();
        verify(window, never()).show();
    }

    @Test
    void shouldCloseResourcesOnlyOnce() {

        // Arrange
        SimulationRuntime runtime =
                createRuntime(Optional.of(window));

        // Act
        runtime.close();
        runtime.close();

        // Assert
        verify(scheduler, times(1)).close();
        verify(window, times(1)).close();
    }

    @Test
    void shouldReleaseResourcesWhenWindowFailsToShow() {

        // Arrange
        RuntimeException failure =
                new IllegalStateException(
                        "Could not show window"
                );

        doThrow(failure)
                .when(window).show();

        SimulationRuntime runtime =
                createRuntime(Optional.of(window));

        // Act
        RuntimeException actualFailure = assertThrows(
                RuntimeException.class,
                runtime::start
        );

        // Assert
        assertSame(failure, actualFailure);

        verify(scheduler, never()).start();
        verify(scheduler).close();
        verify(window).close();

        assertThrows(
                IllegalStateException.class,
                runtime::start
        );
    }

    @Test
    void shouldReleaseResourcesWhenSchedulerFailsToStart() {

        // Arrange
        RuntimeException failure =
                new IllegalStateException(
                        "Could not start scheduler"
                );

        doThrow(failure)
                .when(scheduler).start();

        SimulationRuntime runtime =
                createRuntime(Optional.of(window));

        // Act
        RuntimeException actualFailure = assertThrows(
                RuntimeException.class,
                runtime::start
        );

        // Assert
        assertSame(failure, actualFailure);

        verify(window).show();
        verify(scheduler).close();
        verify(window).close();
    }

    @Test
    void shouldCloseWindowEvenIfSchedulerFailsToClose() {

        // Arrange
        doThrow(new IllegalStateException(
                "Could not close scheduler"
        )).when(scheduler).close();

        SimulationRuntime runtime =
                createRuntime(Optional.of(window));

        // Act & Assert
        assertThrows(
                IllegalStateException.class,
                runtime::close
        );

        verify(window).close();
    }

    private SimulationRuntime createRuntime(
            Optional<SimulationWindow> view
    ) {

        return new SimulationRuntime(
                mock(RoadNetwork.class),
                mock(Taxi.class),
                mock(AStar.class),
                mock(TaxiMovementService.class),
                mock(GeographicalTaxiRequestService.class),
                mock(SimulationTimerService.class),
                mock(TaxiFareSettlementService.class),
                new SimulationClock(),
                scheduler,
                view
        );
    }
}
