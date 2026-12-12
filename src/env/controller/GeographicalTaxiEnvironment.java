package controller;



import bootstrap.SimulationBootstrap;
import bootstrap.SimulationRuntime;

import jason.NoValueException;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.asSyntax.NumberTerm;
import jason.asSyntax.Structure;
import jason.environment.Environment;
import model.taxi.TaxiPositionSnapshot;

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
    public Collection<Literal> getPercepts(String agName) {

        if (!"taxi".equals(agName)) {
            return List.of();
        }

        TaxiPositionSnapshot snapshot = runtime.taxi()
                .getPositionSnapshot();

        List<Literal> percepts = new ArrayList<>();

        percepts.add(
                ASSyntax.createLiteral(
                        "position",
                        ASSyntax.createNumber(snapshot.currentNodeId())
                )
        );

        snapshot.activeMovement().ifPresent(movement ->
                percepts.add(
                        ASSyntax.createLiteral(
                                "moving",
                                ASSyntax.createNumber(movement.fromNodeId()),
                                ASSyntax.createNumber(movement.toNodeId())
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

        if (action.getFunctor().equals("move_to") && action.getArity() == 1) {

            if (!(action.getTerm(0) instanceof NumberTerm node)) {
                return false;
            }

            try {

                double value = node.solve();

                if (!Double.isFinite(value) || value != Math.rint(value) || Math.abs(value) > 9_007_199_254_740_991L) {
                    return false;
                }

                long destinationNodeId = (long) value;

                return runtime.movementService().startMovement(destinationNodeId);

            } catch (NoValueException e) {
                return false;
            }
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
}
