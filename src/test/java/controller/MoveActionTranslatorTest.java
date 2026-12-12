package controller;



import model.Direction;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Structure;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class MoveActionTranslatorTest {

    @ParameterizedTest
    @CsvSource({
            "north, NORTH",
            "south, SOUTH",
            "east, EAST",
            "west, WEST"
    })
    void shouldTranslateValidDirection(
            String direction,
            Direction expected
    ) {
        // Arrange
        Structure action = ASSyntax.createStructure(
                "move",
                ASSyntax.createAtom(direction)
        );

        // Act
        Direction result = MoveActionTranslator.toMoveCommand(action);

        // Assert
        assertEquals(expected, result);
    }
}