package infra.controller.translator.action;


import jason.NoValueException;
import jason.asSyntax.NumberTerm;
import jason.asSyntax.Term;

public final class NodeIdTranslator {

    private static final long MAX_SAFE_INTEGER =
            9_007_199_254_740_991L;

    private NodeIdTranslator() {
    }

    public static long toNodeId(Term term) {

        if (!(term instanceof NumberTerm number)) {
            throw new IllegalArgumentException(
                    "Node ID must be numeric"
            );
        }

        try {

            double value = number.solve();

            if (!Double.isFinite(value)
                    || value != Math.rint(value)
                    || Math.abs(value) > MAX_SAFE_INTEGER) {

                throw new IllegalArgumentException(
                        "Invalid node ID"
                );
            }

            return (long) value;

        } catch (NoValueException e) {
            throw new IllegalArgumentException(
                    "Invalid node ID", e
            );
        }
    }
}
