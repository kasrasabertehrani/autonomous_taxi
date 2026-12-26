package infra.controller;

import application.demand.DemandScheduleProvider;
import infra.bootstrap.SimulationBootstrap;
import infra.bootstrap.SimulationRuntime;
import infra.demand.DemandScenarios;
import infra.demand.ScriptedDemandScheduleProvider;
import infra.view.ObserverModel;
import infra.view.ObserverWindow;
import model.demand.ScheduledRequest;
import model.trip.fare.FarePolicy;

import java.util.List;

/*
 Same simulation as GeographicalTaxiEnvironment, with three requests arriving
 one after another and an observer window. The original environment is unchanged.
 */
public class ObserverTaxiEnvironment extends GeographicalTaxiEnvironment {

    // Same values as GeographicalTaxiEnvironment (they are private there)
    private static final String MAP_RESOURCE = "/filtered_map.osm";
    private static final long INITIAL_NODE_ID = 9168219141L;
    private static final double TAXI_SPEED = 10.0;
    private static final long TICK_INTERVAL_MILLIS = 16L;
    private static final double TIMER_DEADLINE_SECONDS = 15.0;
    private static final long BASE_FARE_CENTS = 200L;
    private static final long FARE_PER_KILOMETER_CENTS = 150L;

    private final Setup setup;
    private ObserverWindow window;

    public ObserverTaxiEnvironment() {
        this(Setup.create());
    }

    private ObserverTaxiEnvironment(Setup setup) {
        super(setup.runtime);
        this.setup = setup;
    }

    @Override
    public void init(String[] args) {

        ObserverModel model = new ObserverModel(
                setup.runtime.roadNetwork(),
                setup.runtime.aStar(),
                setup.runtime.taxi(),
                setup.runtime.clock(),
                setup.requests,
                setup.farePolicy,
                INITIAL_NODE_ID,
                TAXI_SPEED,
                TIMER_DEADLINE_SECONDS
        );

        window = ObserverWindow.create(model, setup.runtime.roadNetwork(), setup.runtime.taxi());

        setup.runtime.clock().addListener(elapsedSeconds -> {
            model.tick(elapsedSeconds);
            window.requestRepaint();
        });

        window.show();
        setup.runtime.start();
    }

    @Override
    public void stop() {
        if (window != null) {
            window.close();
        }
        super.stop();
    }

    private record Setup(
            SimulationRuntime runtime,
            List<ScheduledRequest> requests,
            FarePolicy farePolicy
    ) {
        static Setup create() {
            List<ScheduledRequest> requests = DemandScenarios.countBasedCollection();
            DemandScheduleProvider demand = new ScriptedDemandScheduleProvider(requests);
            FarePolicy farePolicy = new FarePolicy(BASE_FARE_CENTS, FARE_PER_KILOMETER_CENTS);

            try {
                SimulationRuntime runtime = new SimulationBootstrap()
                        .withTripEstimation()
                        .initialize(
                                MAP_RESOURCE,
                                INITIAL_NODE_ID,
                                TAXI_SPEED,
                                TICK_INTERVAL_MILLIS,
                                TIMER_DEADLINE_SECONDS,
                                farePolicy,
                                demand
                        );
                return new Setup(runtime, requests, farePolicy);

            } catch (Exception e) {
                throw new IllegalStateException("Could not initialize observer simulation", e);
            }
        }
    }
}
