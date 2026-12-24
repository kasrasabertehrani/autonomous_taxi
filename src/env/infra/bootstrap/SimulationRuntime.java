package infra.bootstrap;

import application.clock.SimulationClock;
import application.clock.SimulationTimerService;
import application.request.GeographicalTaxiRequestService;
import application.transportation.TaxiTransportationService;

import infra.scheduler.SimulationScheduler;
import infra.view.SimulationWindow;

import model.network.AStar;
import model.network.RoadNetwork;
import model.taxi.Taxi;

import java.util.Objects;
import java.util.Optional;

public final class SimulationRuntime implements AutoCloseable {

    // Domain objects

    private final RoadNetwork roadNetwork;
    private final Taxi taxi;
    private final AStar aStar;

    // Application services

    private final TaxiTransportationService transportationService;
    private final GeographicalTaxiRequestService requestService;
    private final SimulationTimerService timerService;

    // Simulation infrastructure

    private final SimulationClock clock;
    private final SimulationScheduler scheduler;
    private final Optional<SimulationWindow> window;

    // Lifecycle state

    private boolean started;
    private boolean closed;

    SimulationRuntime(
            RoadNetwork roadNetwork,
            Taxi taxi,
            AStar aStar,
            TaxiTransportationService transportationService,
            GeographicalTaxiRequestService requestService,
            SimulationTimerService timerService,
            SimulationClock clock,
            SimulationScheduler scheduler,
            Optional<SimulationWindow> window
    ) {

        this.roadNetwork = roadNetwork;
        this.taxi = taxi;
        this.aStar = aStar;

        this.transportationService = transportationService;
        this.requestService = requestService;
        this.timerService = timerService;

        this.clock = clock;
        this.scheduler = scheduler;

        this.window = Objects.requireNonNull(window);
    }

    // Simulation lifecycle

    public void start() {

        if (started || closed) {

            throw new IllegalStateException(
                    "Simulation cannot be started again"
            );
        }

        try {

            window.ifPresent(SimulationWindow::show);

            scheduler.start();

            started = true;

        } catch (RuntimeException | Error e) {

            try {
                close();

            } catch (RuntimeException | Error cleanupFailure) {

                if (cleanupFailure != e) {
                    e.addSuppressed(cleanupFailure);
                }
            }

            throw e;
        }
    }

    @Override
    public void close() {

        if (closed) {
            return;
        }

        closed = true;

        try {

            scheduler.close();

        } finally {

            window.ifPresent(SimulationWindow::close);
        }
    }

    // Domain accessors

    public RoadNetwork roadNetwork() {
        return roadNetwork;
    }

    public Taxi taxi() {
        return taxi;
    }

    public AStar aStar() {
        return aStar;
    }

    // Application service accessors

    public TaxiTransportationService transportationService() {
        return transportationService;
    }

    public GeographicalTaxiRequestService requestService() {
        return requestService;
    }

    public SimulationTimerService timerService() {
        return timerService;
    }

    // Infrastructure accessors

    public SimulationClock clock() {
        return clock;
    }
}