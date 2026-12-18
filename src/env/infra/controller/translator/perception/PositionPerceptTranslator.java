package infra.controller.translator.perception;

import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import model.taxi.Movement;
import model.taxi.TaxiPositionSnapshot;

import java.util.ArrayList;
import java.util.List;

public final class PositionPerceptTranslator {

    private PositionPerceptTranslator() {
    }

    public static List<Literal> toPercepts(
            TaxiPositionSnapshot snapshot
    ) {

        List<Literal> percepts = new ArrayList<>();

        percepts.add(
                createPositionPercept(snapshot.currentNodeId())
        );

        snapshot.activeMovement()
                .map(PositionPerceptTranslator::createMovementPercept)
                .ifPresent(percepts::add);

        return percepts;
    }

    private static Literal createPositionPercept(long nodeId) {

        return ASSyntax.createLiteral(
                "position",
                ASSyntax.createNumber(nodeId)
        );
    }

    private static Literal createMovementPercept(Movement movement) {

        return ASSyntax.createLiteral(
                "moving",
                ASSyntax.createNumber(movement.fromNodeId()),
                ASSyntax.createNumber(movement.toNodeId())
        );
    }
}