package model;

import model.taxi.Taxi;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TaxiPositionTest {

    @Test
    void shouldBeLocatedAtInitialNodeWhenCreated() {

        // Arrange
        long initialNodeId = 101L;

        // Act
        Taxi taxi = new Taxi(initialNodeId);

        // Assert
        assertEquals(initialNodeId, taxi.getCurrentNode());
    }

    @Test
    void shouldMaintainIndependentPositionsForDifferentTaxis() {

        // Arrange & Act
        Taxi firstTaxi = new Taxi(101L);
        Taxi secondTaxi = new Taxi(205L);

        // Assert
        assertEquals(101L, firstTaxi.getCurrentNode());
        assertEquals(205L, secondTaxi.getCurrentNode());
    }
}
