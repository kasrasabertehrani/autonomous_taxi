package infrastructure.bootstrap;

import application.GeographicalTaxiRequestService;
import application.SimulationClock;
import application.TaxiMovementService;
import infrastructure.SimulationScheduler;
import model.city.AStar;
import model.city.RoadNetwork;
import model.taxi.Taxi;


import infrastructure.view.SimulationWindow;

import javax.swing.SwingUtilities;
import java.lang.reflect.InvocationTargetException;

public final class SimulationRuntime implements AutoCloseable {

    private final RoadNetwork roadNetwork;
    private final Taxi taxi;
    private  final AStar aStar;
    private final TaxiMovementService movementService;
    private final SimulationClock clock;
    private final SimulationScheduler scheduler;
    private final GeographicalTaxiRequestService requestService;

    private SimulationWindow window;

    private boolean started;
    private boolean closed;

    SimulationRuntime(
            RoadNetwork roadNetwork,
            Taxi taxi,
            AStar aStar,
            TaxiMovementService movementService,
            GeographicalTaxiRequestService requestService,
            SimulationClock clock,
            SimulationScheduler scheduler
    ) {

        this.roadNetwork = roadNetwork;
        this.taxi = taxi;
        this.movementService = movementService;
        this.clock = clock;
        this.aStar = aStar;
        this.requestService = requestService;
        this.scheduler = scheduler;
    }

    public RoadNetwork roadNetwork() {
        return roadNetwork;
    }

    public Taxi taxi() {
        return taxi;
    }

    public AStar aStar() {
        return aStar;
    }

    public TaxiMovementService movementService() {
        return movementService;
    }

    public GeographicalTaxiRequestService requestService() {
        return requestService;
    }

    public SimulationClock clock() {
        return clock;
    }

    public void start() {

        scheduler.start();

        started = true;
    }

    public void startWithView(Runnable onUserClose)
            throws InterruptedException,
            InvocationTargetException {

        Runnable initializeView = () -> {

            if (started || closed) {
                throw new IllegalStateException(
                        "Simulation cannot be initialized again"
                );
            }

            try {

                window = new SimulationWindow(
                        roadNetwork,
                        taxi,
                        onUserClose
                );

                clock.addListener(
                        elapsedSeconds ->
                                window.requestRepaint()
                );

                window.show();

                start();

            } catch (RuntimeException e) {

                close();

                throw e;
            }
        };

        if (SwingUtilities.isEventDispatchThread()) {

            initializeView.run();

        } else {

            SwingUtilities.invokeAndWait(initializeView);
        }
    }

    @Override
    public void close() {

        scheduler.close();

        closed = true;

        if (window != null) {
            window.close();
        }
    }
}
