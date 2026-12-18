package infra.controller;



import infra.bootstrap.SimulationBootstrap;
import infra.bootstrap.SimulationRuntime;


import jason.asSyntax.Literal;

import jason.asSyntax.Structure;
import jason.environment.Environment;
import model.request.GeographicalTransportationRequest;
import model.request.RequestId;
import model.taxi.TaxiSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class GeographicalTaxiEnvironment extends Environment {

    private SimulationRuntime runtime;

    public GeographicalTaxiEnvironment() {
    }

    public GeographicalTaxiEnvironment(SimulationRuntime runtime) {

        this.runtime = Objects.requireNonNull(runtime);
    }

    @Override
    public void init(String[] args) {

        try {

            runtime = new SimulationBootstrap()
                    .initializeWithView(
                            "/filtered_map.osm",
                            9168219141L,
                            10.0,
                            16,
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

        if (action.getFunctor().equals("submit_demo_request")
                && action.getArity() == 0) {

            return submitDemoRequest();
        }

        if (action.getFunctor().equals("move_to")
                && action.getArity() == 1) {

            try {

                long destination = NodeIdTranslator.toNodeId(
                        action.getTerm(0)
                );

                long origin = runtime.taxi().getCurrentNode();

                return runtime.movementService()
                        .startRoute(List.of(origin, destination));

            } catch (IllegalArgumentException e) {
                return false;
            }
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

                GeographicalTransportationRequest request =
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

    private boolean submitDemoRequest() {

        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        10846511251L,
                        9061554485L
                );

        return runtime.requestService()
                .processRequest(request);
    }


    public List<Long> findPath(long start, long destination) {
        return runtime.aStar().findPath(start, destination);
    }
}
