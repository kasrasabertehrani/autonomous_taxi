package infrastructure.view;

import model.city.Node;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import infrastructure.view.MapProjection;

import java.awt.geom.Point2D;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MapProjectionTest {

    private static final double DELTA = 0.000001;

    private Node southWest;
    private Node southEast;
    private Node northWest;
    private Node northEast;
    private Node center;

    private List<Node> nodes;

    @BeforeEach
    void setUp() {

        southWest = new Node(1L, -1.0, 10.0);
        southEast = new Node(2L, -1.0, 12.0);

        northWest = new Node(3L, 1.0, 10.0);
        northEast = new Node(4L, 1.0, 12.0);

        center = new Node(5L, 0.0, 11.0);

        nodes = List.of(
                southWest,
                southEast,
                northWest,
                northEast,
                center
        );
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "Square viewport, 200, 200, 20, 20, 20, 180, 180",
            "Wide viewport, 800, 400, 20, 220, 20, 580, 380",
            "Tall viewport, 400, 800, 20, 20, 220, 380, 580",
            "Larger viewport, 1000, 800, 30, 130, 30, 870, 770"
    })
    void shouldProjectMapWithCorrectOrientationAndAspectRatio(
            String scenario,
            int width,
            int height,
            int padding,
            double left,
            double top,
            double right,
            double bottom
    ) {

        MapProjection projection =
                new MapProjection(nodes, width, height, padding);

        assertPoint(left, top, projection.project(northWest));
        assertPoint(right, top, projection.project(northEast));
        assertPoint(left, bottom, projection.project(southWest));
        assertPoint(right, bottom, projection.project(southEast));
        assertPoint(width / 2.0, height / 2.0, projection.project(center));
    }

    @Test
    void shouldCorrectLongitudeAccordingToLatitude() {

        // Arrange
        Node first = new Node(1L, 59.0, 10.0);
        Node second = new Node(2L, 61.0, 14.0);

        MapProjection projection = new MapProjection(
                List.of(first, second),
                200,
                200,
                20
        );

        // Act & Assert
        assertPoint(20, 180, projection.project(first));
        assertPoint(180, 20, projection.project(second));
    }

    @Test
    void shouldPlaceSingleNodeAtViewportCenter() {

        // Arrange
        Node node = new Node(1L, 44.51, 11.34);

        MapProjection projection = new MapProjection(
                List.of(node),
                1000,
                800,
                30
        );

        // Act
        Point2D point = projection.project(node);

        // Assert
        assertPoint(500, 400, point);
    }

    @Test
    void shouldProjectVerticalRoadWithoutDivisionByZero() {

        // Arrange
        Node north = new Node(1L, 1.0, 10.0);
        Node south = new Node(2L, -1.0, 10.0);

        MapProjection projection = new MapProjection(
                List.of(north, south),
                200,
                200,
                20
        );

        // Act & Assert
        assertPoint(100, 20, projection.project(north));
        assertPoint(100, 180, projection.project(south));
    }

    @Test
    void shouldProjectHorizontalRoadWithoutDivisionByZero() {

        // Arrange
        Node west = new Node(1L, 0.0, 10.0);
        Node east = new Node(2L, 0.0, 12.0);

        MapProjection projection = new MapProjection(
                List.of(west, east),
                200,
                200,
                20
        );

        // Act & Assert
        assertPoint(20, 100, projection.project(west));
        assertPoint(180, 100, projection.project(east));
    }

    @Test
    void shouldKeepMapInsideSmallViewport() {

        // Arrange
        MapProjection projection =
                new MapProjection(nodes, 20, 20, 30);

        // Act
        Point2D first = projection.project(northWest);
        Point2D second = projection.project(southEast);

        // Assert
        assertTrue(first.getX() >= 0);
        assertTrue(first.getY() >= 0);

        assertTrue(second.getX() <= 20);
        assertTrue(second.getY() <= 20);

        assertTrue(first.getX() < second.getX());
        assertTrue(first.getY() < second.getY());
    }

    @Test
    void shouldRejectEmptyNodeCollection() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new MapProjection(
                        List.of(), 200, 200, 20
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "Zero width, 0, 200, 20",
            "Zero height, 200, 0, 20",
            "Negative width, -1, 200, 20",
            "Negative height, 200, -1, 20",
            "Negative padding, 200, 200, -1"
    })
    void shouldRejectInvalidViewportConfiguration(
            String scenario, int width, int height, int padding
    ) {

        assertThrows(
                IllegalArgumentException.class,
                () -> new MapProjection(nodes, width, height, padding)
        );
    }

    private void assertPoint(
            double expectedX,
            double expectedY,
            Point2D actual
    ) {

        assertEquals(expectedX, actual.getX(), DELTA);
        assertEquals(expectedY, actual.getY(), DELTA);
    }
}
