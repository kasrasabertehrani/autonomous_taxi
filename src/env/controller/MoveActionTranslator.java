package controller;

import model.Direction;
import jason.asSyntax.Structure;

public class MoveActionTranslator {
    public static Direction toMoveCommand(Structure action) {

        String direction = action.getTerm(0).toString().toUpperCase();

        return switch (direction) {
            case "NORTH" -> Direction.NORTH;
            case "SOUTH" -> Direction.SOUTH;
            case "EAST" -> Direction.EAST;
            case "WEST" -> Direction.WEST;
            default -> throw new IllegalArgumentException("Invalid direction: " + direction);
        };
    }
}
