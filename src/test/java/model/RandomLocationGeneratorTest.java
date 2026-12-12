package model;

import jason.environment.grid.Location;
import org.junit.jupiter.api.Test;

import java.util.random.RandomGenerator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class RandomLocationGeneratorTest {

    @Test
    void shouldGenerateExpectedLocation() {
        // Arrange
        RandomGenerator random = mock(RandomGenerator.class);

        when(random.nextInt(10)).thenReturn(3, 5);

        LocationGenerator generator =
                new RandomLocationGenerator(random, 10, 10);

        // Act
        Location location = generator.generateLocation();

        // Assert
        assertEquals(new Location(3, 5), location);
    }
}
