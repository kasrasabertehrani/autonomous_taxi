package controller;



import bootstrap.SimulationBootstrap;
import bootstrap.SimulationRuntime;


import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;

import jason.asSyntax.Structure;
import jason.environment.Environment;
import model.request.GeographicalTransportationRequest;
import model.request.RequestId;
import model.taxi.TaxiPositionSnapshot;
import model.taxi.TaxiSnapshot;
import model.taxi.TaxiTransportationSnapshot;

import java.util.ArrayList;
import java.util.Collection;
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

            runtime = new SimulationBootstrap().initialize(
                    "/filtered_map.osm",
                    9168219141L,
                    10.0,
                    50
            );

            runtime.startWithView(() -> {});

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

                return runtime.movementService()
                        .startMovement(destination);

            } catch (IllegalArgumentException e) {
                return false;
            }
        }

        if (action.getFunctor().equals("accept_request")) {

            try {

                GeographicalTransportationRequest request =
                        GeographicalAcceptRequestActionTranslator
                                .toRequest(action);

                return runtime.requestService().acceptRequest(request);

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
                        2400707716L,
                        1455212850L
                );

        return runtime.requestService()
                .processRequest(request);
    }


    public List<Long> findPath(long start, long destination) {
        return runtime.aStar().findPath(start, destination);
    }
}
