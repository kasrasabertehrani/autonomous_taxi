package infra.controller.translator;



import infra.controller.translator.action.NodeIdTranslator;
import jason.asSyntax.ASSyntax;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class NodeIdTranslatorTest {

    @Test
    void shouldTranslateValidNodeId() {

        // Arrange
        long expected = 9168219141L;

        var term = ASSyntax.createNumber(expected);

        // Act
        long result = NodeIdTranslator.toNodeId(term);

        // Assert
        assertEquals(expected, result);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "100.5",
            "destination",
            "\"destination\"",
            "X",
            "9007199254740992"
    })
    void shouldRejectInvalidNodeId(String source)
            throws Exception {

        // Arrange
        var term = ASSyntax.parseTerm(source);

        // Act & Assert
        assertThrows(
                IllegalArgumentException.class,
                () -> NodeIdTranslator.toNodeId(term)
        );
    }
}
