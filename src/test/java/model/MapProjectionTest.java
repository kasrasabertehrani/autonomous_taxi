package model;

import model.city.Node;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import view.MapProjection;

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

    @Test
    void shouldProjectNodesWithCorrectOrientation() {

        // Arrange
        MapProjection projection =
                new MapProjection(nodes, 200, 200, 20);

        // Act & Assert
        assertPoint(20, 20, projection.project(northWest));
        assertPoint(180, 20, projection.project(northEast));

        assertPoint(20, 180, projection.project(southWest));
        assertPoint(180, 180, projection.project(southEast));
    }

    @Test
    void shouldProjectMapCenterToViewportCenter() {

        // Arrange
        MapProjection projection =
                new MapProjection(nodes, 1000, 800, 30);

        // Act
        Point2D point = projection.project(center);

        // Assert
        assertPoint(500, 400, point);
    }

    @Test
    void shouldPreserveAspectRatioInWideViewport() {

        // Arrange
        MapProjection projection =
                new MapProjection(nodes, 800, 400, 20);

        // Act & Assert
        assertPoint(220, 20, projection.project(northWest));
        assertPoint(580, 380, projection.project(southEast));
    }

    @Test
    void shouldPreserveAspectRatioInTallViewport() {

        // Arrange
        MapProjection projection =
                new MapProjection(nodes, 400, 800, 20);

        // Act & Assert
        assertPoint(20, 220, projection.project(northWest));
        assertPoint(380, 580, projection.project(southEast));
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

    @Test
    void shouldRejectInvalidViewportDimensions() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new MapProjection(nodes, 0, 200, 20)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new MapProjection(nodes, 200, 0, 20)
        );
    }

    @Test
    void shouldRejectNegativePadding() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new MapProjection(nodes, 200, 200, -1)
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
