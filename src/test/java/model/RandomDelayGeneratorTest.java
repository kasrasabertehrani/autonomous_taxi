package model;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertTrue;

public class RandomDelayGeneratorTest {
    @Test
    void shouldGenerateDelayWithinSpecifiedRange() {
        // Arrange
        Random random = new Random(42);

        DelayGenerator generator =
                new RandomDelayGenerator(random, 1, 10);

        // Act & Assert
        for (int i = 0; i < 100; i++) {
            int delay = generator.generateDelay();

            assertTrue(delay >= 1 && delay <= 10);
        }
    }
}
