package infrastructure.bootstrap;

import application.*;

import infrastructure.controller.JasonTaxiRequestDispatcher;
import infrastructure.OsmMapDataSource;
import infrastructure.SimulationScheduler;

import model.city.AStar;
import model.city.MapData;
import model.city.RoadNetwork;
import model.taxi.Taxi;

public class SimulationBootstrap {

    public SimulationRuntime initialize(
            String mapResource,
            long initialNodeId,
            double taxiSpeed,
            long tickIntervalMillis
    ) throws Exception {

        // 1. Load geographical data

        var dataSource =
                new OsmMapDataSource(mapResource);

        MapLoader mapLoader =
                new MapLoader(dataSource);

        MapData mapData = mapLoader.load();

        // 2. Construct geographical infrastructure

        RoadNetwork roadNetwork =
                new RoadNetworkBuilder().build(mapData);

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

        // 5. Construct application services


        TaxiMovementService movementService =
                new TaxiMovementService(
                        roadNetwork,
                        taxi
                );

        GeographicalTaxiRequestService requestService =
                new GeographicalTaxiRequestService(
                        roadNetwork,
                        taxi,
                        aStar,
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