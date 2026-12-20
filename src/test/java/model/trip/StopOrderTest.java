package model.trip;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StopOrderTest {

    private static final long A = 101L;
    private static final long B = 102L;

    @Test
    void shouldCreateValidStopOrder() {

        // Act
        StopOrder order = new StopOrder(A, B);

        // Assert
        assertEquals(A, order.before());
        assertEquals(B, order.after());
    }

    @Test
    void shouldRejectOrderingStopBeforeItself() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new StopOrder(A, A)
        );
    }
}