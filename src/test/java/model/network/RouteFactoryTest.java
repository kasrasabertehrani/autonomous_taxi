package model.network;



import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RouteFactoryTest {

    private static final long A = 101L;
    private static final long B = 102L;
    private static final long C = 103L;
    private static final long D = 104L;

    @Test
    void shouldConstructRouteFromNodesAndDistances() {

        Route expected = new Route(List.of(
                new RouteSegment(A, B, 3.0),
                new RouteSegment(B, C, 2.0),
                new RouteSegment(C, D, 7.0)
        ));

        Route actual = RouteFactory.create(
                List.of(A, B, C, D),
                List.of(3.0, 2.0, 7.0)
        );

        assertEquals(expected, actual);
    }

    @Test
    void shouldConstructSingleSegmentRoute() {

        Route route = RouteFactory.create(
                List.of(A, B),
                List.of(3.0)
        );

        assertEquals(
                List.of(new RouteSegment(A, B, 3.0)),
                route.segments()
        );
    }

    @Test
    void shouldRejectInsufficientDistances() {

        assertThrows(
                IllegalArgumentException.class,
                () -> RouteFactory.create(
                        List.of(A, B, C),
                        List.of(3.0)
                )
        );
    }

    @Test
    void shouldRejectExcessiveDistances() {

        assertThrows(
                IllegalArgumentException.class,
                () -> RouteFactory.create(
                        List.of(A, B),
                        List.of(3.0, 2.0)
                )
        );
    }

    @Test
    void shouldRejectEmptyPath() {

        assertThrows(
                IllegalArgumentException.class,
                () -> RouteFactory.create(
                        List.of(),
                        List.of()
                )
        );
    }

    @Test
    void shouldRejectPathContainingOnlyOneNode() {

        assertThrows(
                IllegalArgumentException.class,
                () -> RouteFactory.create(
                        List.of(A),
                        List.of()
                )
        );
    }

    @Test
    void shouldRejectInvalidSegmentDistance() {

        assertThrows(
                IllegalArgumentException.class,
                () -> RouteFactory.create(
                        List.of(A, B),
                        List.of(-3.0)
                )
        );
    }

    @Test
    void shouldAllowZeroLengthSegments() {

        Route route = RouteFactory.create(
                List.of(A, B, C),
                List.of(0.0, 5.0)
        );

        assertEquals(5.0, route.totalDistance());

        assertEquals(
                new RouteSegment(A, B, 0.0),
                route.segments().getFirst()
        );
    }
}
