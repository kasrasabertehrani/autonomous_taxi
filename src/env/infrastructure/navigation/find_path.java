package infrastructure.navigation;

import infrastructure.controller.GeographicalTaxiEnvironment;
import infrastructure.controller.NodeIdTranslator;
import jason.architecture.AgArch;
import jason.asSemantics.DefaultInternalAction;
import jason.asSemantics.TransitionSystem;
import jason.asSemantics.Unifier;
import jason.asSyntax.*;
import jason.infra.local.LocalAgArch;

import java.util.List;

public class find_path extends DefaultInternalAction {

    @Override
    public Object execute(
            TransitionSystem ts,
            Unifier un,
            Term[] args
    ) throws Exception {

        if (args.length != 3) {
            return false;
        }

        try {

            long start = NodeIdTranslator.toNodeId(args[0]);
            long destination = NodeIdTranslator.toNodeId(args[1]);

            GeographicalTaxiEnvironment environment =
                    getEnvironment(ts);

            if (environment == null) {
                return false;
            }

            List<Long> path =
                    environment.findPath(start, destination);

            ListTerm route = ASSyntax.createList();

            for (long nodeId : path) {
                route.add(ASSyntax.createNumber(nodeId));
            }

            return un.unifies(args[2], route);

        } catch (IllegalArgumentException e) {
            return false;
        }
    }



    private GeographicalTaxiEnvironment getEnvironment(
            TransitionSystem ts
    ) {

        AgArch architecture = ts.getAgArch();

        while (architecture != null) {

            if (architecture instanceof LocalAgArch local) {

                if (local.getEnvInfraTier() != null
                        && local.getEnvInfraTier()
                        .getUserEnvironment()
                        instanceof GeographicalTaxiEnvironment env) {

                    return env;
                }
            }

            architecture = architecture.getNextAgArch();
        }

        return null;
    }
}