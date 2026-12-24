package integration.simulation;

import application.network.RoadNetworkBuilder;
import application.clock.SimulationClock;
import application.transportation.TaxiTransportationService;


import infra.utils.OsmMapDataSource;

import model.network.AStar;
import model.network.RoadNetwork;
import model.network.RoadNetworkService;
import model.taxi.Movement;
import model.taxi.Taxi;
import model.taxi.TaxiPositionSnapshot;

import infra.view.MapProjection;
import infra.view.TaxiPositionProjection;

import org.junit.jupiter.api.Test;

import java.awt.geom.Point2D;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static integration.support.SimulationTestDefaults.DEFAULT_FARE_POLICY;

class GeographicalSimulationTest {

    private static final long A = 9168219141L;
    private static final long B = 2400707716L;
    private static final long C = 1455212850L;

    private static final double TAXI_SPEED = 10.0;
    private static final double DELTA = 0.000001;

    @Test
    void shouldSimulateConsecutiveMovementsOnRealRoadNetwork()
            throws Exception {

        // Arrange
        RoadNetworkBuilder builder =
                new RoadNetworkBuilder(
                        new OsmMapDataSource("/filtered_map.osm")
                );

        RoadNetwork roadNetwork = builder.build();

        Taxi taxi = new Taxi(A, TAXI_SPEED);

        RoadNetworkService roadNetworkService =
                new RoadNetworkService(
                        roadNetwork,
                        new AStar(roadNetwork)
                );

        TaxiTransportationService taxiMovementService =
                new TaxiTransportationService(
                        roadNetworkService,
                        taxi,
                        DEFAULT_FARE_POLICY
                );

        SimulationClock clock = new SimulationClock();

        clock.addListener(taxiMovementService);

        MapProjection mapProjection = new MapProjection(
                roadNetwork.getNodes(),
                1000,
                800,
                30
        );

        TaxiPositionProjection taxiProjection =
                new TaxiPositionProjection(roadNetwork);

        // Verify initial position

        assertStationaryAt(taxi, A);

        assertPoint(
                mapProjection.project(roadNetwork.getNode(A)),
                taxiProjection.project(
                        taxi.getPositionSnapshot(),
                        mapProjection
                )
        );

        // Start first movement: A -> B

        assertTrue(
                taxiMovementService.startRoute(List.of(A, B))
        );

        Movement firstMovement =
                taxi.getActiveMovement().orElseThrow();

        double firstTravelTime =
                firstMovement.totalDistance() / TAXI_SPEED;

        // Advance halfway towards B

        clock.tick(firstTravelTime * 0.5);

        TaxiPositionSnapshot halfway =
                taxi.getPositionSnapshot();

        assertEquals(A, halfway.currentNodeId());

        assertEquals(
                0.5,
                halfway.activeMovement()
                        .orElseThrow()
                        .progress(),
                DELTA
        );

        Point2D startPoint =
                mapProjection.project(roadNetwork.getNode(A));

        Point2D destinationPoint =
                mapProjection.project(roadNetwork.getNode(B));

        Point2D expectedMidpoint = new Point2D.Double(
                (startPoint.getX()
                        + destinationPoint.getX()) / 2.0,

                (startPoint.getY()
                        + destinationPoint.getY()) / 2.0
        );

        assertPoint(
                expectedMidpoint,
                taxiProjection.project(
                        halfway,
                        mapProjection
                )
        );

        // Complete first movement

        clock.tick(firstTravelTime * 0.51);

        assertStationaryAt(taxi, B);

        assertPoint(
                destinationPoint,
                taxiProjection.project(
                        taxi.getPositionSnapshot(),
                        mapProjection
                )
        );

        // Start second movement: B -> C

        assertTrue(
                taxiMovementService.startRoute(List.of(B, C))
        );

        Movement secondMovement =
                taxi.getActiveMovement().orElseThrow();

        assertEquals(B, secondMovement.fromNodeId());
        assertEquals(C, secondMovement.toNodeId());

        double secondTravelTime =
                secondMovement.totalDistance() / TAXI_SPEED;

        // Complete second movement

        clock.tick(secondTravelTime * 1.01);

        assertStationaryAt(taxi, C);

        assertPoint(
                mapProjection.project(roadNetwork.getNode(C)),
                taxiProjection.project(
                        taxi.getPositionSnapshot(),
                        mapProjection
                )
        );

        // Verify that further ticks do not move an idle taxi

        clock.tick(5.0);

        assertStationaryAt(taxi, C);
    }

    private void assertStationaryAt(
            Taxi taxi,
            long expectedNode
    ) {

        TaxiPositionSnapshot snapshot =
                taxi.getPositionSnapshot();

        assertEquals(expectedNode, snapshot.currentNodeId());

        assertTrue(snapshot.activeMovement().isEmpty());
    }

    private void assertPoint(
            Point2D expected,
            Point2D actual
    ) {

        assertEquals(
                expected.getX(),
                actual.getX(),
                DELTA
        );

        assertEquals(
                expected.getY(),
                actual.getY(),
                DELTA
        );
    }
}
