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
import jason.asSyntax.Literal;

import jason.asSyntax.Structure;
import jason.environment.Environment;
import model.taxi.TaxiSnapshot;
import model.trip.TripRequest;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class GeographicalTaxiEnvironment extends Environment {

    private SimulationRuntime runtime;
    private static final double TIMER_DEADLINE_SECONDS = 15.0;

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

            runtime = new SimulationBootstrap()
                    .initializeWithView(
                            "/filtered_map.osm",
                            9168219141L,
                            10.0,
                            16,
                            TIMER_DEADLINE_SECONDS,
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

                return runtime.movementService()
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

            return runtime.taxi().pickup();
        }

        if (action.getFunctor().equals("dropoff")
                && action.getArity() == 0) {

            return runtime.taxi().dropOff();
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
