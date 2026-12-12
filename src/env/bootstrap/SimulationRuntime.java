package bootstrap;

import application.SimulationClock;
import application.TaxiMovementService;
import infrastructure.SimulationScheduler;
import model.city.RoadNetwork;
import model.taxi.Taxi;

public final class SimulationRuntime implements AutoCloseable {

    private final RoadNetwork roadNetwork;
    private final Taxi taxi;
    private final TaxiMovementService movementService;
    private final SimulationClock clock;
    private final SimulationScheduler scheduler;

    SimulationRuntime(
            RoadNetwork roadNetwork,
            Taxi taxi,
            TaxiMovementService movementService,
            SimulationClock clock,
            SimulationScheduler scheduler
    ) {

        this.roadNetwork = roadNetwork;
        this.taxi = taxi;
        this.movementService = movementService;
        this.clock = clock;
        this.scheduler = scheduler;
    }

    public RoadNetwork roadNetwork() {
        return roadNetwork;
    }

    public Taxi taxi() {
        return taxi;
    }

    public TaxiMovementService movementService() {
        return movementService;
    }

    public SimulationClock clock() {
        return clock;
    }

    public void start() {
        scheduler.start();
    }

    @Override
    public void close() {
        scheduler.close();
    }
}
