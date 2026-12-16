package infra.bootstrap;

import application.*;

import infra.controller.JasonTaxiRequestDispatcher;
import infra.OsmMapDataSource;
import infra.SimulationScheduler;

import model.city.AStar;
import model.city.MapData;
import model.city.RoadNetwork;
import model.service.RoadNetworkService;
import model.taxi.Taxi;

public class SimulationBootstrap {

    public SimulationRuntime initialize(
            String mapResource,
            long initialNodeId,
            double taxiSpeed,
            long tickIntervalMillis
    ) throws Exception {

       

        // 1. Construct road network

        RoadNetworkBuilder roadNetworkBuilder =
                new RoadNetworkBuilder(
                        new OsmMapDataSource(mapResource)
                );

        RoadNetwork roadNetwork =
                roadNetworkBuilder.build();


        // 3. Validate initial position

        if (roadNetwork.getNode(initialNodeId) == null) {
            throw new IllegalArgumentException(
                    "Unknown initial taxi node: "
                            + initialNodeId
            );
        }

        // 4. Construct domain objects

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

        // 5. Construct application services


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

        // 6. Initialize the simulation clock

        SimulationClock clock =
                new SimulationClock();

        clock.addListener(movementService);

        // 7. Construct the scheduler

        SimulationScheduler scheduler =
                new SimulationScheduler(
                        clock,
                        tickIntervalMillis
                );

        // 8. Return the assembled simulation

        return new SimulationRuntime(
                roadNetwork,
                taxi,
                aStar,
                movementService,
                requestService,
                clock,
                scheduler
        );
    }
}