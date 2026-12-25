package infra.controller;



import application.demand.DemandScheduleProvider;
import infra.bootstrap.SimulationBootstrap;
import infra.bootstrap.SimulationRuntime;


import infra.controller.translator.action.FollowRouteActionTranslator;
import infra.controller.translator.action.GeographicalAcceptRequestActionTranslator;
import infra.controller.translator.perception.PositionPerceptTranslator;
import infra.controller.translator.perception.TransportationPerceptTranslator;
import infra.demand.DemandScenarios;
import infra.demand.ScriptedDemandScheduleProvider;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;

import jason.asSyntax.Structure;
import jason.environment.Environment;
import model.taxi.TaxiSnapshot;
import model.trip.TripRequest;
import model.trip.fare.FarePolicy;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class GeographicalTaxiEnvironment extends Environment {

    private SimulationRuntime runtime;

    private static final String MAP_RESOURCE =
            "/filtered_map.osm";

    private static final long INITIAL_NODE_ID = 9168219141L;
    private static final double TAXI_SPEED = 10.0;
    private static final long TICK_INTERVAL_MILLIS = 16L;
    private static final double TIMER_DEADLINE_SECONDS = 15.0;
    private static final long BASE_FARE_CENTS = 200L;
    private static final long FARE_PER_KILOMETER_CENTS = 150L;

    public GeographicalTaxiEnvironment() {
    }

    public GeographicalTaxiEnvironment(SimulationRuntime runtime) {

        this.runtime = Objects.requireNonNull(runtime);
    }

    @Override
    public void init(String[] args) {

        try {

            DemandScheduleProvider demandProvider =
                    new ScriptedDemandScheduleProvider(
                            DemandScenarios.basicTransportation()
                    );

            FarePolicy farePolicy = new FarePolicy(
                    BASE_FARE_CENTS,
                    FARE_PER_KILOMETER_CENTS
            );

            runtime = new SimulationBootstrap()
                    .withTripEstimation()
                    .initializeWithView(
                            MAP_RESOURCE,
                            INITIAL_NODE_ID,
                            TAXI_SPEED,
                            TICK_INTERVAL_MILLIS,
                            TIMER_DEADLINE_SECONDS,
                            farePolicy,
                            demandProvider,
                            () -> {}
                    );

            runtime.start();

        } catch (Exception e) {

            if (runtime != null) {
                runtime.close();
            }

            throw new IllegalStateException(
                    "Could not initialize geographical simulation",
                    e
            );
        }
    }

    @Override
    public List<Literal> getPercepts(String agName) {

        if (!"taxi".equals(agName)) {
            return List.of();
        }

        TaxiSnapshot snapshot = runtime.taxi().getSnapshot();

        List<Literal> percepts = new ArrayList<>();

        percepts.addAll(
                PositionPerceptTranslator.toPercepts(
                        snapshot.position()
                )
        );

        percepts.addAll(
                TransportationPerceptTranslator.toPercepts(
                        snapshot.transportation()
                )
        );

        percepts.add(
                ASSyntax.createLiteral(
                        "earned_income",
                        ASSyntax.createNumber(
                                snapshot.earnedIncomeCents()
                        )
                )
        );

        return percepts;
    }

    @Override
    public boolean executeAction(
            String agName,
            Structure action
    ) {

        if (!"taxi".equals(agName)) {
            return false;
        }

        if (action.getFunctor().equals("start_timer")
                && action.getArity() == 0) {

            return runtime.timerService().startTimer();
        }

        if (action.getFunctor().equals("reset_timer")
                && action.getArity() == 0) {

            runtime.timerService().resetTimer();

            return true;
        }

        if ("follow_route".equals(action.getFunctor())) {

            try {

                List<Long> nodeIds =
                        FollowRouteActionTranslator.toNodeIds(action);

                return runtime.transportationService()
                        .startRoute(nodeIds);

            } catch (IllegalArgumentException e) {
                return false;
            }
        }

        if (action.getFunctor().equals("accept_request")) {

            try {

                TripRequest request =
                        GeographicalAcceptRequestActionTranslator
                                .toRequest(action);

                return runtime.requestService()
                        .acceptRequest(request);

            } catch (IllegalArgumentException e) {
                return false;
            }
        }

        if (action.getFunctor().equals("pickup")
                && action.getArity() == 0) {

            return runtime.transportationService().pickup();
        }

        if (action.getFunctor().equals("dropoff")
                && action.getArity() == 0) {

            return runtime.transportationService().dropOff();
        }

        return false;
    }

    @Override
    public void stop() {

        try {

            if (runtime != null) {
                runtime.close();
            }

        } finally {

            super.stop();
        }
    }



    public List<Long> findPath(long start, long destination) {
        return runtime.aStar().findPath(start, destination);
    }
}
