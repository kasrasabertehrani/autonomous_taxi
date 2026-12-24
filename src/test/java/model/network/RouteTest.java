package model.network;



import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RouteTest {

    private static final RouteSegment FIRST =
            new RouteSegment(101L, 102L, 10.0);

    private static final RouteSegment SECOND =
            new RouteSegment(102L, 103L, 20.0);

    @Test
    void shouldCreateRouteWithConnectedSegments() {

        Route route = new Route(List.of(FIRST, SECOND));

        assertEquals(
                List.of(FIRST, SECOND),
                route.segments()
        );

        assertEquals(101L, route.startNodeId());
        assertEquals(103L, route.destinationNodeId());
        assertEquals(30.0, route.totalDistance());
    }

    @Test
    void shouldAllowSingleSegmentRoute() {

        Route route = new Route(List.of(FIRST));

        assertEquals(101L, route.startNodeId());
        assertEquals(102L, route.destinationNodeId());
        assertEquals(10.0, route.totalDistance());
    }

    @Test
    void shouldRejectEmptyRoute() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new Route(List.of())
        );
    }

    @Test
    void shouldRejectDisconnectedSegments() {

        RouteSegment disconnected =
                new RouteSegment(104L, 105L, 20.0);

        assertThrows(
                IllegalArgumentException.class,
                () -> new Route(
                        List.of(FIRST, disconnected)
                )
        );
    }

    @Test
    void shouldRejectNullSegmentList() {

        assertThrows(
                NullPointerException.class,
                () -> new Route(null)
        );
    }

    @Test
    void shouldRejectNullSegments() {

        assertThrows(
                NullPointerException.class,
                () -> new Route(
                        Arrays.asList(FIRST, null)
                )
        );
    }

    @Test
    void shouldNotBeAffectedByChangesToOriginalList() {

        List<RouteSegment> segments =
                new ArrayList<>(List.of(FIRST, SECOND));

        Route route = new Route(segments);

        segments.clear();

        assertEquals(
                List.of(FIRST, SECOND),
                route.segments()
        );
    }

    @Test
    void shouldNotAllowModificationOfSegments() {

        Route route = new Route(List.of(FIRST, SECOND));

        assertThrows(
                UnsupportedOperationException.class,
                () -> route.segments().clear()
        );
    }

    @Test
    void shouldAllowRouteThatRevisitsNode() {

        RouteSegment returning =
                new RouteSegment(102L, 101L, 10.0);

        Route route = new Route(
                List.of(FIRST, returning)
        );

        assertEquals(101L, route.destinationNodeId());
        assertEquals(20.0, route.totalDistance());
    }
}
