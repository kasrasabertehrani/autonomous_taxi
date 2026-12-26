package infra.bootstrap;

import application.clock.SimulationClock;
import application.clock.SimulationTimerService;
import application.demand.DemandReplayService;
import application.demand.DemandScheduleProvider;
import application.estimation.TripEstimationService;
import application.network.RoadNetworkBuilder;
import application.request.GeographicalTaxiRequestDispatcher;
import application.request.GeographicalTaxiRequestService;
import application.transportation.TaxiTransportationService;

import infra.controller.dispatcher.JasonTaxiRequestDispatcher;
import infra.controller.dispatcher.JasonTimerExpirationDispatcher;
import infra.controller.dispatcher.JasonTripEstimateDispatcher;
import infra.scheduler.SimulationScheduler;
import infra.utils.OsmMapDataSource;
import infra.view.SimulationWindow;

import model.network.AStar;
import model.network.RoadNetwork;
import model.demand.DemandSchedule;
import model.network.RoadNetworkService;
import model.taxi.Taxi;
import model.time.Timer;
import model.trip.fare.FarePolicy;
import model.trip.planning.AStarRouteEstimator;
import model.trip.planning.BruteForceTripPlanner;

import java.util.Optional;

public class SimulationBootstrap {

    private boolean tripEstimation = false;

    // Opt-in: send request_estimate after each request. Off by default so
    // tests that supply their own estimates are not affected.
/*
#TODO requesting estimates causes some tests which use their own estimates to fail.
Temporary workaround: tripEstimation is off by default.
 */
    public SimulationBootstrap withTripEstimation() {

        this.tripEstimation = true;

        return this;
    }

    // Initialization without view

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

        Timer timer = new Timer(
                timerDeadlineSeconds
        );

        AStar aStar = new AStar(roadNetwork);

        RoadNetworkService roadNetworkService =
                new RoadNetworkService(
                        roadNetwork,
                        aStar
                );

        // 4. Construct application services

        TaxiTransportationService transportationService =
                new TaxiTransportationService(
                        roadNetworkService,
                        taxi,
                        farePolicy
                );

        GeographicalTaxiRequestService requestService =
                createRequestService(
                        roadNetworkService,
                        roadNetwork,
                        aStar,
                        taxi,
                        timer,
                        taxiSpeed,
                        farePolicy
                );

        SimulationTimerService timerService =
                new SimulationTimerService(
                        timer,
                        new JasonTimerExpirationDispatcher()
                );

        // 5. Initialize simulation clock

        SimulationClock clock = new SimulationClock();

        clock.addListener(transportationService);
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
                    transportationService,
                    requestService,
                    timerService,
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

    // With trip estimation, each request is followed by its request_estimate

    private GeographicalTaxiRequestService createRequestService(
            RoadNetworkService roadNetworkService,
            RoadNetwork roadNetwork,
            AStar aStar,
            Taxi taxi,
            Timer timer,
            double taxiSpeed,
            FarePolicy farePolicy
    ) {

        GeographicalTaxiRequestDispatcher requestDispatcher =
                new JasonTaxiRequestDispatcher();

        if (!tripEstimation) {

            return new GeographicalTaxiRequestService(
                    roadNetworkService,
                    taxi,
                    timer,
                    requestDispatcher
            );
        }

        TripEstimationService estimationService =
                new TripEstimationService(
                        new BruteForceTripPlanner(
                                new AStarRouteEstimator(
                                        roadNetwork,
                                        aStar,
                                        taxiSpeed
                                )
                        ),
                        farePolicy
                );

        return new GeographicalTaxiRequestService(
                roadNetworkService,
                taxi,
                timer,
                requestDispatcher,
                estimationService,
                new JasonTripEstimateDispatcher()
        );
    }
}