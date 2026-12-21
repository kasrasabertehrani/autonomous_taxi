package infra.bootstrap;

import application.clock.SimulationClock;
import application.demand.DemandReplayService;
import application.demand.DemandScheduleProvider;
import application.movement.TaxiMovementService;
import application.network.RoadNetworkBuilder;
import application.request.GeographicalTaxiRequestService;

import infra.controller.dispatcher.JasonTaxiRequestDispatcher;
import infra.utils.OsmMapDataSource;
import infra.scheduler.SimulationScheduler;
import infra.view.SimulationWindow;

import model.city.AStar;
import model.city.RoadNetwork;
import model.demand.DemandSchedule;
import model.service.RoadNetworkService;
import model.taxi.Taxi;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class SimulationBootstrap {

    private static final DemandScheduleProvider EMPTY_DEMAND_PROVIDER =
            () -> new DemandSchedule(List.of());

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
                demandProvider,
                Optional.empty()
        );
    }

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

        return initialize(
                mapResource,
                initialNodeId,
                taxiSpeed,
                tickIntervalMillis,
                demandProvider,
                Optional.of(onUserClose)
        );
    }

    private SimulationRuntime initialize(
            String mapResource,
            long initialNodeId,
            double taxiSpeed,
            long tickIntervalMillis,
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
                        new JasonTaxiRequestDispatcher()
                );

        // 5. Initialize simulation clock

        SimulationClock clock = new SimulationClock();

        clock.addListener(movementService);

        // 6. Load and configure customer demand

        DemandSchedule demandSchedule =
                Objects.requireNonNull(demandProvider)
                        .load();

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