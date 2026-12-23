package infra.bootstrap;

import application.clock.SimulationClock;
import application.clock.SimulationTimerService;
import application.demand.DemandReplayService;
import application.demand.DemandScheduleProvider;
import application.movement.TaxiMovementService;
import application.network.RoadNetworkBuilder;
import application.request.GeographicalTaxiRequestService;
import application.fare.TaxiFareSettlementService;

import infra.controller.dispatcher.JasonTaxiRequestDispatcher;
import infra.controller.dispatcher.JasonTimerExpirationDispatcher;
import infra.scheduler.SimulationScheduler;
import infra.utils.OsmMapDataSource;
import infra.view.SimulationWindow;

import model.city.AStar;
import model.city.RoadNetwork;
import model.demand.DemandSchedule;
import model.service.RoadNetworkService;
import model.taxi.Taxi;
import model.time.Timer;
import model.trip.fare.FarePolicy;

import java.util.List;
import java.util.Optional;

public class SimulationBootstrap {

    private static final double DEFAULT_TIMER_DEADLINE = 15.0;

    private static final FarePolicy DEFAULT_FARE_POLICY =
            new FarePolicy(200L, 150L);

    private static final DemandScheduleProvider EMPTY_DEMAND_PROVIDER =
            () -> new DemandSchedule(List.of());


    // Initialization without view

    public SimulationRuntime initialize(
            String mapResource,
            long initialNodeId,
            double taxiSpeed,
            long tickIntervalMillis
    ) throws Exception {

        return initialize(
                mapResource,
                initialNodeId,
                taxiSpeed,
                tickIntervalMillis,
                DEFAULT_TIMER_DEADLINE
        );
    }

    public SimulationRuntime initialize(
            String mapResource,
            long initialNodeId,
            double taxiSpeed,
            long tickIntervalMillis,
            double timerDeadlineSeconds
    ) throws Exception {

        return initialize(
                mapResource,
                initialNodeId,
                taxiSpeed,
                tickIntervalMillis,
                timerDeadlineSeconds,
                EMPTY_DEMAND_PROVIDER
        );
    }

    public SimulationRuntime initialize(
            String mapResource,
            long initialNodeId,
            double taxiSpeed,
            long tickIntervalMillis,
            DemandScheduleProvider demandProvider
    ) throws Exception {

        return initialize(
                mapResource,
                initialNodeId,
                taxiSpeed,
                tickIntervalMillis,
                DEFAULT_TIMER_DEADLINE,
                demandProvider
        );
    }

    public SimulationRuntime initialize(
            String mapResource,
            long initialNodeId,
            double taxiSpeed,
            long tickIntervalMillis,
            double timerDeadlineSeconds,
            DemandScheduleProvider demandProvider
    ) throws Exception {

        return initialize(
                mapResource,
                initialNodeId,
                taxiSpeed,
                tickIntervalMillis,
                timerDeadlineSeconds,
                DEFAULT_FARE_POLICY,
                demandProvider
        );
    }

    public SimulationRuntime initialize(
            String mapResource,
            long initialNodeId,
            double taxiSpeed,
            long tickIntervalMillis,
            double timerDeadlineSeconds,
            FarePolicy farePolicy,
            DemandScheduleProvider demandProvider
    ) throws Exception {

        return initialize(
                mapResource,
                initialNodeId,
                taxiSpeed,
                tickIntervalMillis,
                timerDeadlineSeconds,
                farePolicy,
                demandProvider,
                Optional.empty()
        );
    }


    // Initialization with view

    public SimulationRuntime initializeWithView(
            String mapResource,
            long initialNodeId,
            double taxiSpeed,
            long tickIntervalMillis,
            Runnable onUserClose
    ) throws Exception {

        return initializeWithView(
                mapResource,
                initialNodeId,
                taxiSpeed,
                tickIntervalMillis,
                DEFAULT_TIMER_DEADLINE,
                onUserClose
        );
    }

    public SimulationRuntime initializeWithView(
            String mapResource,
            long initialNodeId,
            double taxiSpeed,
            long tickIntervalMillis,
            double timerDeadlineSeconds,
            Runnable onUserClose
    ) throws Exception {

        return initializeWithView(
                mapResource,
                initialNodeId,
                taxiSpeed,
                tickIntervalMillis,
                timerDeadlineSeconds,
                EMPTY_DEMAND_PROVIDER,
                onUserClose
        );
    }

    public SimulationRuntime initializeWithView(
            String mapResource,
            long initialNodeId,
            double taxiSpeed,
            long tickIntervalMillis,
            DemandScheduleProvider demandProvider,
            Runnable onUserClose
    ) throws Exception {

        return initializeWithView(
                mapResource,
                initialNodeId,
                taxiSpeed,
                tickIntervalMillis,
                DEFAULT_TIMER_DEADLINE,
                demandProvider,
                onUserClose
        );
    }

    public SimulationRuntime initializeWithView(
            String mapResource,
            long initialNodeId,
            double taxiSpeed,
            long tickIntervalMillis,
            double timerDeadlineSeconds,
            DemandScheduleProvider demandProvider,
            Runnable onUserClose
    ) throws Exception {

        return initializeWithView(
                mapResource,
                initialNodeId,
                taxiSpeed,
                tickIntervalMillis,
                timerDeadlineSeconds,
                DEFAULT_FARE_POLICY,
                demandProvider,
                onUserClose
        );
    }

    public SimulationRuntime initializeWithView(
            String mapResource,
            long initialNodeId,
            double taxiSpeed,
            long tickIntervalMillis,
            double timerDeadlineSeconds,
            FarePolicy farePolicy,
            DemandScheduleProvider demandProvider,
            Runnable onUserClose
    ) throws Exception {

        return initialize(
                mapResource,
                initialNodeId,
                taxiSpeed,
                tickIntervalMillis,
                timerDeadlineSeconds,
                farePolicy,
                demandProvider,
                Optional.of(onUserClose)
        );
    }


    // Assemble simulation

    private SimulationRuntime initialize(
            String mapResource,
            long initialNodeId,
            double taxiSpeed,
            long tickIntervalMillis,
            double timerDeadlineSeconds,
            FarePolicy farePolicy,
            DemandScheduleProvider demandProvider,
            Optional<Runnable> onUserClose
    ) throws Exception {

        // 1. Construct road network

        RoadNetworkBuilder roadNetworkBuilder =
                new RoadNetworkBuilder(
                        new OsmMapDataSource(mapResource)
                );

        RoadNetwork roadNetwork =
                roadNetworkBuilder.build();

        // 2. Validate initial position

        if (roadNetwork.getNode(initialNodeId) == null) {

            throw new IllegalArgumentException(
                    "Unknown initial taxi node: "
                            + initialNodeId
            );
        }

        // 3. Construct domain objects and services

        Taxi taxi = new Taxi(
                initialNodeId,
                taxiSpeed
        );

        Timer timer = new Timer(timerDeadlineSeconds);

        AStar aStar = new AStar(roadNetwork);

        RoadNetworkService roadNetworkService =
                new RoadNetworkService(
                        roadNetwork,
                        aStar
                );

        // 4. Construct application services

        TaxiMovementService movementService =
                new TaxiMovementService(
                        roadNetworkService,
                        taxi
                );

        GeographicalTaxiRequestService requestService =
                new GeographicalTaxiRequestService(
                        roadNetworkService,
                        taxi,
                        timer,
                        new JasonTaxiRequestDispatcher()
                );

        SimulationTimerService timerService =
                new SimulationTimerService(
                        timer,
                        new JasonTimerExpirationDispatcher()
                );

        TaxiFareSettlementService fareSettlementService =
                new TaxiFareSettlementService(
                        taxi,
                        farePolicy
                );

        // 5. Initialize simulation clock

        SimulationClock clock = new SimulationClock();

        clock.addListener(movementService);
        clock.addListener(timerService);

        // 6. Configure demand replay

        DemandSchedule demandSchedule =
                demandProvider.load();

        DemandReplayService demandReplayService =
                new DemandReplayService(
                        demandSchedule,
                        clock,
                        requestService
                );

        clock.addListener(demandReplayService);

        // 7. Construct scheduler

        SimulationScheduler scheduler =
                new SimulationScheduler(
                        clock,
                        tickIntervalMillis
                );

        // 8. Configure optional view

        Optional<SimulationWindow> window =
                Optional.empty();

        try {

            window = onUserClose.map(
                    callback -> SimulationWindow.create(
                            roadNetwork,
                            taxi,
                            callback
                    )
            );

            window.ifPresent(
                    view -> clock.addListener(
                            elapsedSeconds ->
                                    view.requestRepaint()
                    )
            );

            // 9. Return assembled simulation

            return new SimulationRuntime(
                    roadNetwork,
                    taxi,
                    aStar,
                    movementService,
                    requestService,
                    timerService,
                    fareSettlementService,
                    clock,
                    scheduler,
                    window
            );

        } catch (RuntimeException | Error e) {

            try {
                scheduler.close();

            } catch (RuntimeException | Error cleanupFailure) {

                if (cleanupFailure != e) {
                    e.addSuppressed(cleanupFailure);
                }
            }

            try {
                window.ifPresent(SimulationWindow::close);

            } catch (RuntimeException | Error cleanupFailure) {

                if (cleanupFailure != e) {
                    e.addSuppressed(cleanupFailure);
                }
            }

            throw e;
        }
    }
}