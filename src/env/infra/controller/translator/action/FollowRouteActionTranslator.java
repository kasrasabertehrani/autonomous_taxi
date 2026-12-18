package infra.controller.translator.action;



import jason.asSyntax.ListTerm;
import jason.asSyntax.Structure;
import jason.asSyntax.Term;

import java.util.ArrayList;
import java.util.List;

public final class FollowRouteActionTranslator {

    private FollowRouteActionTranslator() {
    }

    public static List<Long> toNodeIds(Structure action) {

        if (action == null
                || !"follow_route".equals(action.getFunctor())
                || action.getArity() != 1) {

            throw new IllegalArgumentException(
                    "Expected follow_route(List)"
            );
        }

        Term argument = action.getTerm(0);

        if (!argument.isList()
                || !(argument instanceof ListTerm nodeTerms)) {

            throw new IllegalArgumentException(
                    "Expected a list of node IDs"
            );
        }

        if (nodeTerms.getTail() != null) {
            throw new IllegalArgumentException(
                    "Route must be a closed list"
            );
        }

        List<Long> nodeIds = new ArrayList<>();

        for (Term term : nodeTerms) {
            nodeIds.add(NodeIdTranslator.toNodeId(term));
        }

        return List.copyOf(nodeIds);
    }
}
