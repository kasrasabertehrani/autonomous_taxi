package controller;



import jason.environment.grid.Location;
import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.random.RandomGenerator;

import static org.junit.jupiter.api.Assertions.*;

class LegacyTaxiBootstrapTest {

    @Test
    void shouldInitializeLegacySimulationWithoutGui() {

        // Arrange
        LegacyTaxiBootstrap bootstrap =
                new LegacyTaxiBootstrap();

        RandomGenerator random = new Random(42);

        // Act
        LegacyTaxiBootstrap.Components components =
                bootstrap.create(random);

        // Assert
        assertNotNull(components.model());
        assertNotNull(components.taxi());
        assertNotNull(components.service());
        assertNotNull(components.cancellationGenerator());

        assertSame(random, components.random());

        assertTrue(components.taxi().isAvailable());

        Location location =
                components.model().getTaxiLocation();

        assertNotNull(location);

        assertTrue(location.x >= 0 && location.x < 10);
        assertTrue(location.y >= 0 && location.y < 10);
    }

    @Test
    void shouldCreateIndependentSimulationInstances() {

        // Arrange
        LegacyTaxiBootstrap bootstrap =
                new LegacyTaxiBootstrap();

        // Act
        var first = bootstrap.create(new Random(42));
        var second = bootstrap.create(new Random(42));

        // Assert
        assertNotSame(first.taxi(), second.taxi());
        assertNotSame(first.model(), second.model());
        assertNotSame(first.service(), second.service());

        assertNotSame(
                first.cancellationGenerator(),
                second.cancellationGenerator()
        );
    }
}
