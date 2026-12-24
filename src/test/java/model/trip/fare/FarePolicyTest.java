package model.trip.fare;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FarePolicyTest {

    private static final long BASE_FARE = 200L;
    private static final long FARE_PER_KILOMETER = 150L;

    private FarePolicy farePolicy;

    @BeforeEach
    void setUp() {

        farePolicy = new FarePolicy(
                BASE_FARE,
                FARE_PER_KILOMETER
        );
    }

    @Test
    void shouldRejectNegativeBaseFare() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new FarePolicy(-100L, 150L)
        );
    }

    @Test
    void shouldRejectNegativeFarePerKilometer() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new FarePolicy(200L, -150L)
        );
    }

    @Test
    void shouldCalculateBaseFareForZeroDistance() {

        // Act
        long fare = farePolicy.calculateFare(0.0);

        // Assert
        assertEquals(200L, fare);
    }

    @Test
    void shouldCalculateFareForOneKilometer() {

        // Act
        long fare = farePolicy.calculateFare(1000.0);

        // Assert
        assertEquals(350L, fare);
    }

    @Test
    void shouldCalculateFareForMultipleKilometers() {

        // Act
        long fare = farePolicy.calculateFare(2500.0);

        // Assert
        assertEquals(575L, fare);
    }

    @Test
    void shouldCalculateFareForDistanceBelowOneKilometer() {

        // Act
        long fare = farePolicy.calculateFare(500.0);

        // Assert
        assertEquals(275L, fare);
    }

    @Test
    void shouldSupportDifferentFareConfigurations() {

        // Arrange
        FarePolicy anotherPolicy =
                new FarePolicy(300L, 200L);

        // Act
        long fare = anotherPolicy.calculateFare(3000.0);

        // Assert
        assertEquals(900L, fare);
    }

    @Test
    void shouldSupportZeroBaseFare() {

        // Arrange
        FarePolicy policy =
                new FarePolicy(0L, 150L);

        // Act
        long fare = policy.calculateFare(2000.0);

        // Assert
        assertEquals(300L, fare);
    }

    @Test
    void shouldSupportFlatFare() {

        // Arrange
        FarePolicy policy =
                new FarePolicy(500L, 0L);

        // Act
        long fare = policy.calculateFare(3000.0);

        // Assert
        assertEquals(500L, fare);
    }

    @Test
    void shouldRoundFareToNearestCent() {

        // Arrange
        // Distance charge: 1.5 cents

        double distance = 10.0;

        // Act
        long fare = farePolicy.calculateFare(distance);

        // Assert
        assertEquals(202L, fare);
    }

    @Test
    void shouldRoundDownWhenFractionIsBelowHalfCent() {

        // Arrange
        // Distance charge: 0.15 cents

        double distance = 1.0;

        // Act
        long fare = farePolicy.calculateFare(distance);

        // Assert
        assertEquals(200L, fare);
    }

    @Test
    void shouldRejectNegativeDistance() {

        assertThrows(
                IllegalArgumentException.class,
                () -> farePolicy.calculateFare(-10.0)
        );
    }

    @Test
    void shouldRejectNonFiniteDistance() {

        assertThrows(
                IllegalArgumentException.class,
                () -> farePolicy.calculateFare(Double.NaN)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> farePolicy.calculateFare(
                        Double.POSITIVE_INFINITY
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> farePolicy.calculateFare(
                        Double.NEGATIVE_INFINITY
                )
        );
    }
}