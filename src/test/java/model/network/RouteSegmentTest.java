package model.network;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class RouteSegmentTest {

    @Test
    void shouldCreateValidRouteSegment() {

        RouteSegment segment =
                new RouteSegment(101L, 102L, 10.0);

        assertEquals(101L, segment.fromNodeId());
        assertEquals(102L, segment.toNodeId());
        assertEquals(10.0, segment.distance());
    }

    @ParameterizedTest
    @ValueSource(doubles = {
            -1.0,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY
    })
    void shouldRejectInvalidDistance(double distance) {

        assertThrows(
                IllegalArgumentException.class,
                () -> new RouteSegment(
                        101L, 102L, distance
                )
        );
    }

    @Test
    void shouldAllowZeroLengthSegment() {

        RouteSegment segment =
                new RouteSegment(101L, 102L, 0.0);

        assertEquals(0.0, segment.distance());
    }
}