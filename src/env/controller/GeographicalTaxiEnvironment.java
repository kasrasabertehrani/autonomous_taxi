package controller;



import bootstrap.SimulationBootstrap;
import bootstrap.SimulationRuntime;

import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.asSyntax.Structure;
import jason.environment.Environment;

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

        long currentNode = runtime.taxi()
                .getPositionSnapshot()
                .currentNodeId();

        return List.of(
                ASSyntax.createLiteral(
                        "position",
                        ASSyntax.createNumber(currentNode)
                )
        );
    }

    @Override
    public boolean executeAction(
            String agName,
            Structure action
    ) {

        // Geographical actions will be implemented
        // in subsequent increments.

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
