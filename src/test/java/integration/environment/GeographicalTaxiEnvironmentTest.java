package integration.environment;

import infra.controller.GeographicalTaxiEnvironment;

import infra.bootstrap.SimulationBootstrap;
import infra.bootstrap.SimulationRuntime;

import jason.asSyntax.ASSyntax;

import jason.asSyntax.Literal;
import jason.asSyntax.Structure;
import model.network.Node;
import model.network.Route;
import model.network.RouteSegment;
import model.trip.RequestId;
import model.taxi.Movement;
import model.taxi.TaxiSnapshot;

import model.trip.TripRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;

import static integration.support.SimulationTestDefaults.*;
import static org.junit.jupiter.api.Assertions.*;

class GeographicalTaxiEnvironmentTest {

    private static final long A = 9168219141L;
    private static final long B = 2400707716L;
    private static final long C = 1455212850L;
    private static final long UNREACHABLE_NODE = 250762010L;

    private static final double TAXI_SPEED = 10.0;

    private SimulationRuntime runtime;
    private GeographicalTaxiEnvironment environment;

    @BeforeEach
    void setUp() throws Exception {

        runtime = new SimulationBootstrap().initialize(
                "/filtered_map.osm",
                A,
                TAXI_SPEED,
                50,
                DEFAULT_TIMER_DEADLINE,
                DEFAULT_FARE_POLICY,
                EMPTY_DEMAND_PROVIDER
        );

        environment = new GeographicalTaxiEnvironment(runtime);
    }

    @AfterEach
    void tearDown() {

        if (environment != null) {
            environment.stop();
        } else if (runtime != null) {
            runtime.close();
        }
    }

    @Test
    void shouldExecuteMovementActionAndUpdatePerceptsThroughoutLifecycle() {

        // Arrange
        Structure action = ASSyntax.createStructure(
                "follow_route",
                ASSyntax.createList(
                        ASSyntax.createNumber(A),
                        ASSyntax.createNumber(B)
                )
        );

        // Verify initial state
        assertFalse(runtime.taxi().isMoving());
        assertPositionPercept(A);
        assertNoMovingPercept();

        // Act: initiate movement
        boolean result = environment.executeAction("taxi", action);

        // Verify movement initiation
        assertTrue(result);
        assertTrue(runtime.taxi().isMoving());

        Movement movement = runtime.taxi()
                .getActiveMovement()
                .orElseThrow();

        assertEquals(A, movement.fromNodeId());
        assertEquals(B, movement.toNodeId());

        assertPositionPercept(A);
        assertMovingPercept(A, B);

        double travelTime = movement.totalDistance() / TAXI_SPEED;

        // Act: advance halfway
        runtime.clock().tick(travelTime * 0.5);

        assertTrue(runtime.taxi().isMoving());
        assertPositionPercept(A);
        assertMovingPercept(A, B);

        // Act: complete movement
        runtime.clock().tick(travelTime * 0.51);

        assertFalse(runtime.taxi().isMoving());
        assertTrue(runtime.taxi().getActiveMovement().isEmpty());
        assertEquals(B, runtime.taxi().getCurrentNode());
        assertPositionPercept(B);
        assertNoMovingPercept();
    }

    @Test
    void shouldCompleteTransportationLifecycleThroughEnvironment() {

        // Arrange
        RequestId requestId = new RequestId("request-1");

        TripRequest request = TripRequest.direct(
                requestId,
                B,
                C
        );

        // 1. Verify initial state
        assertTrue(runtime.taxi().isAvailable());
        assertFalse(runtime.taxi().hasPassenger());
        assertFalse(runtime.taxi().isMoving());
        assertTrue(runtime.taxi().getCurrentRequest().isEmpty());
        assertTrue(runtime.taxi().getLastCompletedRequestId().isEmpty());
        assertPositionPercept(A);
        assertTaxiStatusPercept("available");
        assertTrue(getCurrentRequestPercepts().isEmpty());
        assertNoMovingPercept();

        // 2. Accept transportation request
        assertTrue(environment.executeAction(
                "taxi",
                ASSyntax.createStructure(
                        "accept_request",
                        ASSyntax.createString(requestId.id()),
                        ASSyntax.createNumber(B),
                        ASSyntax.createNumber(C)
                )
        ));

        assertEquals(Optional.of(request), runtime.taxi().getCurrentRequest());
        assertFalse(runtime.taxi().isAvailable());
        assertFalse(runtime.taxi().hasPassenger());
        assertFalse(runtime.taxi().isMoving());
        assertPositionPercept(A);
        assertTaxiStatusPercept("going_to_pickup");
        assertCurrentRequestPercept(request);
        assertNoMovingPercept();

        // 3. Travel towards pickup node
        assertTrue(environment.executeAction(
                "taxi",
                ASSyntax.createStructure("follow_route", ASSyntax.createList(
                        ASSyntax.createNumber(A),
                        ASSyntax.createNumber(B)
                ))
        ));

        assertTrue(runtime.taxi().isMoving());
        assertFalse(runtime.taxi().hasPassenger());
        assertMovingPercept(A, B);
        assertPositionPercept(A);
        assertTaxiStatusPercept("going_to_pickup");
        assertCurrentRequestPercept(request);

        completeActiveMovement();

        assertEquals(B, runtime.taxi().getCurrentNode());
        assertFalse(runtime.taxi().isMoving());
        assertFalse(runtime.taxi().hasPassenger());
        assertPositionPercept(B);
        assertTaxiStatusPercept("going_to_pickup");
        assertCurrentRequestPercept(request);
        assertNoMovingPercept();

        // 4. Pick up passenger
        assertTrue(environment.executeAction(
                "taxi", ASSyntax.createStructure("pickup")
        ));

        assertTrue(runtime.taxi().hasPassenger());
        assertFalse(runtime.taxi().isAvailable());
        assertFalse(runtime.taxi().isMoving());
        assertEquals(Optional.of(request), runtime.taxi().getCurrentRequest());
        assertPositionPercept(B);
        assertTaxiStatusPercept("transporting");
        assertCurrentRequestPercept(request);
        assertNoMovingPercept();

        // 5. Travel towards destination
        assertTrue(environment.executeAction(
                "taxi",
                ASSyntax.createStructure("follow_route", ASSyntax.createList(
                        ASSyntax.createNumber(B),
                        ASSyntax.createNumber(C)
                ))
        ));

        assertTrue(runtime.taxi().isMoving());
        assertTrue(runtime.taxi().hasPassenger());
        assertPositionPercept(B);
        assertMovingPercept(B, C);
        assertTaxiStatusPercept("transporting");
        assertCurrentRequestPercept(request);

        completeActiveMovement();

        assertEquals(C, runtime.taxi().getCurrentNode());
        assertFalse(runtime.taxi().isMoving());
        assertTrue(runtime.taxi().hasPassenger());
        assertFalse(runtime.taxi().isAvailable());
        assertTrue(runtime.taxi().getLastCompletedRequestId().isEmpty());
        assertPositionPercept(C);
        assertTaxiStatusPercept("transporting");
        assertCurrentRequestPercept(request);
        assertNoMovingPercept();

        // 6. Drop off passenger
        assertTrue(environment.executeAction(
                "taxi", ASSyntax.createStructure("dropoff")
        ));

        // 7. Verify final domain state and percepts
        assertEquals(C, runtime.taxi().getCurrentNode());
        assertTrue(runtime.taxi().isAvailable());
        assertFalse(runtime.taxi().hasPassenger());
        assertFalse(runtime.taxi().isMoving());
        assertTrue(runtime.taxi().getCurrentRequest().isEmpty());
        assertTrue(runtime.taxi().getActiveMovement().isEmpty());
        assertEquals(Optional.of(requestId), runtime.taxi().getLastCompletedRequestId());
        assertPositionPercept(C);
        assertTaxiStatusPercept("available");
        assertTrue(getCurrentRequestPercepts().isEmpty());
        assertNoMovingPercept();
    }

    @Test
    void shouldNotProvideTaxiPerceptsToUnrelatedAgent() {

        assertTrue(
                environment.getPercepts("unknown").isEmpty()
        );
    }

    @Test
    void shouldCloseSimulationRuntimeWhenEnvironmentStops() {

        // Act
        environment.stop();
        environment = null;

        // Assert
        assertThrows(
                IllegalStateException.class,
                runtime::start
        );
    }

    @Test
    void shouldRejectMovementToNonAdjacentNode() {

        // Arrange
        long destination = runtime.roadNetwork()
                .getNodes()
                .stream()
                .mapToLong(Node::id)
                .filter(id -> id != A)
                .filter(id -> runtime.roadNetwork()
                        .findEdge(A, id).isEmpty())
                .findFirst()
                .orElseThrow();

        Structure action = ASSyntax.createStructure(
                "follow_route",
                ASSyntax.createList(
                        ASSyntax.createNumber(A),
                        ASSyntax.createNumber(destination)
                )
        );

        // Act
        boolean result = environment.executeAction(
                "taxi",
                action
        );

        // Assert
        assertFalse(result);
        assertFalse(runtime.taxi().isMoving());
        assertPositionPercept(A);
    }

    @Test
    void shouldRejectMovementWhenTaxiIsAlreadyMoving() {

        // Arrange
        assertTrue(
                runtime.transportationService().startRoute(
                        List.of(A, B)
                )
        );

        Movement originalMovement = runtime.taxi()
                .getActiveMovement()
                .orElseThrow();

        Structure action = ASSyntax.createStructure(
                "follow_route",
                ASSyntax.createList(
                        ASSyntax.createNumber(A),
                        ASSyntax.createNumber(B)
                )
        );

        // Act
        boolean result = environment.executeAction(
                "taxi",
                action
        );

        // Assert
        assertFalse(result);

        assertTrue(runtime.taxi().isMoving());

        assertEquals(
                originalMovement,
                runtime.taxi()
                        .getActiveMovement()
                        .orElseThrow()
        );
    }

    @Test
    void shouldRejectNewRequestWhenTaxiHasAcceptedRequest() {

        // Arrange
        TripRequest originalRequest = new TripRequest(
                new RequestId("request-1"),
                B,
                C,
                List.of(),
                List.of()
        );

        assertTrue(runtime.taxi().acceptRequest(originalRequest));

        Structure action = ASSyntax.createStructure(
                "accept_request",
                ASSyntax.createString("request-2"),
                ASSyntax.createNumber(B),
                ASSyntax.createNumber(C)
        );

        // Act
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertFalse(result);
        assertFalse(runtime.taxi().isAvailable());

        assertEquals(
                Optional.of(originalRequest),
                runtime.taxi().getCurrentRequest()
        );

        assertFalse(runtime.taxi().hasPassenger());
        assertFalse(runtime.taxi().isMoving());
    }

    @Test
    void shouldRejectPickupActionAtIncorrectNode() {
        TripRequest originalRequest = new TripRequest(
                new RequestId("request-1"),
                B,
                C,
                List.of(),
                List.of()
        );

        // Arrange
        TripRequest request = new TripRequest(
                new RequestId("request-1"),
                B,
                C,
                List.of(),
                List.of()
        );

        assertTrue(runtime.taxi().acceptRequest(request));

        Structure action = ASSyntax.createStructure("pickup");

        // Act
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertFalse(result);
        assertFalse(runtime.taxi().hasPassenger());

        assertEquals(
                Optional.of(request),
                runtime.taxi().getCurrentRequest()
        );
    }

    @Test
    void shouldRejectDropoffActionAtIncorrectNode() {

        // Arrange
        TripRequest request = new TripRequest(
                new RequestId("request-1"),
                A,
                B,
                List.of(),
                List.of()
        );

        assertTrue(runtime.taxi().acceptRequest(request));
        assertTrue(runtime.taxi().pickup());

        Structure action = ASSyntax.createStructure("dropoff");

        // Act
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertFalse(result);
        assertTrue(runtime.taxi().hasPassenger());
        assertFalse(runtime.taxi().isAvailable());

        assertEquals(
                Optional.of(request),
                runtime.taxi().getCurrentRequest()
        );

        assertTrue(
                runtime.taxi().getLastCompletedRequestId().isEmpty()
        );
    }

    @Test
    void shouldRejectRequestWithUnreachableDestinationNode() {

        // Arrange
        assertNotNull(
                runtime.roadNetwork().getNode(UNREACHABLE_NODE)
        );

        assertFalse(
                runtime.aStar()
                        .findPath(A, B)
                        .isEmpty()
        );

        assertTrue(
                runtime.aStar()
                        .findPath(B, UNREACHABLE_NODE)
                        .isEmpty()
        );

        Structure action = ASSyntax.createStructure(
                "accept_request",
                ASSyntax.createString("request-1"),
                ASSyntax.createNumber(B),
                ASSyntax.createNumber(UNREACHABLE_NODE)
        );

        // Act
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertFalse(result);
        assertTrue(runtime.taxi().isAvailable());
        assertTrue(runtime.taxi().getCurrentRequest().isEmpty());
        assertFalse(runtime.taxi().hasPassenger());
        assertFalse(runtime.taxi().isMoving());

        assertTaxiStatusPercept("available");
        assertTrue(getCurrentRequestPercepts().isEmpty());
    }

    @Test
    void shouldRejectRequestAcceptanceWhileTaxiIsMoving() {

        // Arrange
        assertTrue(environment.executeAction(
                "taxi",
                ASSyntax.createStructure(
                        "follow_route",
                        ASSyntax.createList(
                                ASSyntax.createNumber(A),
                                ASSyntax.createNumber(B)
                        )
                )
        ));

        assertTrue(runtime.taxi().isMoving());
        assertTrue(runtime.taxi().isAvailable());

        Movement originalMovement = runtime.taxi()
                .getActiveMovement()
                .orElseThrow();

        Structure action = ASSyntax.createStructure(
                "accept_request",
                ASSyntax.createString("request-1"),
                ASSyntax.createNumber(B),
                ASSyntax.createNumber(C)
        );

        // Act
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertFalse(result);

        assertTrue(runtime.taxi().isAvailable());
        assertTrue(runtime.taxi().isMoving());
        assertFalse(runtime.taxi().hasPassenger());
        assertTrue(runtime.taxi().getCurrentRequest().isEmpty());

        assertEquals(
                Optional.of(originalMovement),
                runtime.taxi().getActiveMovement()
        );

        assertPositionPercept(A);
        assertMovingPercept(A, B);
        assertTaxiStatusPercept("available");
        assertTrue(getCurrentRequestPercepts().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "unsupported_action(100)",
            "accept_request",
            "accept_request(\"request-1\", " + B + ")",
            "accept_request(\"request-1\", " + B + ", " + C + ", 300)",
            "accept_request(123, " + B + ", " + C + ")",
            "accept_request(\"request-1\", pickup, " + C + ")",
            "accept_request(\"request-1\", " + B + ", destination)",
            "accept_request(\"request-1\", " + B + ".5, " + C + ")",
            "accept_request(\"request-1\", " + B + ", " + C + ".5)",
            "accept_request(\"request-1\", X, " + C + ")",
            "follow_route",
            "follow_route(" + A + ")",
            "follow_route([" + A + ", " + B + "], " + C + ")",
            "follow_route([])",
            "follow_route([" + A + "])",
            "follow_route([" + A + ", destination])",
            "follow_route([" + A + ", \"destination\"])",
            "follow_route([" + A + ", " + B + ".5])",
            "follow_route([" + A + ", X])",
            "follow_route([" + A + ", " + B + " | Tail])"
    })
    void shouldRejectMalformedActions(String actionSource) throws Exception {

        // Arrange
        Structure action = ASSyntax.parseStructure(actionSource);

        // Act & Assert
        assertActionRejectedWithoutChangingState("taxi", action);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "accept_request(\"request-1\", " + B + ", " + C + ")",
            "follow_route([" + A + ", " + B + ", " + C + "])"
    })
    void shouldRejectUnauthorizedStationaryActions(String actionSource)
            throws Exception {

        // Arrange
        Structure action = ASSyntax.parseStructure(actionSource);

        // Act & Assert
        assertActionRejectedWithoutChangingState("unknown", action);
    }

    @ParameterizedTest
    @CsvSource({
            "taxi, pickup(" + A + ")",
            "unknown, pickup"
    })
    void shouldRejectInvalidPickupActions(String agent, String actionSource)
            throws Exception {

        // Arrange
        TripRequest request = new TripRequest(
                new RequestId("request-1"),
                A,
                C,
                List.of(),
                List.of()
        );

        assertTrue(runtime.taxi().acceptRequest(request));
        Structure action = ASSyntax.parseStructure(actionSource);

        // Act & Assert
        assertActionRejectedWithoutChangingState(agent, action);
    }

    @ParameterizedTest
    @CsvSource({
            "taxi, dropoff(" + B + ")",
            "unknown, dropoff"
    })
    void shouldRejectInvalidDropoffActions(String agent, String actionSource)
            throws Exception {

        // Arrange
        TripRequest request = new TripRequest(
                new RequestId("request-1"),
                A,
                B,
                List.of(),
                List.of()
        );

        assertTrue(runtime.taxi().acceptRequest(request));
        assertTrue(runtime.taxi().pickup());
        assertTrue(runtime.taxi().startRoute(new Route(List.of(
                new RouteSegment(A, B, 100.0)
        ))));

        completeActiveMovement();

        assertEquals(B, runtime.taxi().getCurrentNode());
        assertTrue(runtime.taxi().hasPassenger());

        Structure action = ASSyntax.parseStructure(actionSource);

        // Act & Assert
        assertActionRejectedWithoutChangingState(agent, action);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "invalid-id", "customer-1"})
    void shouldRejectInvalidRequestIdentifiers(String id) {

        // Arrange
        Structure action = ASSyntax.createStructure(
                "accept_request",
                ASSyntax.createString(id),
                ASSyntax.createNumber(B),
                ASSyntax.createNumber(C)
        );

        // Act & Assert
        assertActionRejectedWithoutChangingState("taxi", action);
    }
    @Test
    void shouldExecuteCompleteRouteAndUpdatePerceptsThroughoutLifecycle()
            throws Exception {

        // Arrange
        Structure action = ASSyntax.parseStructure(
                "follow_route([" + A + ", " + B + ", " + C + "])"
        );

        assertFalse(runtime.taxi().isMoving());
        assertPositionPercept(A);
        assertNoMovingPercept();

        // Act: initiate the complete route
        boolean result = environment.executeAction("taxi", action);

        // Assert: first segment
        assertTrue(result);
        assertTrue(runtime.taxi().isMoving());

        Movement firstMovement = runtime.taxi()
                .getActiveMovement()
                .orElseThrow();

        assertEquals(A, firstMovement.fromNodeId());
        assertEquals(B, firstMovement.toNodeId());

        assertPositionPercept(A);
        assertMovingPercept(A, B);

        // Act: reach the intermediate node
        double firstSegmentTime =
                firstMovement.totalDistance() / TAXI_SPEED;

        runtime.clock().tick(Math.nextUp(firstSegmentTime));

        // Assert: second segment starts automatically
        assertEquals(B, runtime.taxi().getCurrentNode());
        assertTrue(runtime.taxi().isMoving());

        Movement secondMovement = runtime.taxi()
                .getActiveMovement()
                .orElseThrow();

        assertEquals(B, secondMovement.fromNodeId());
        assertEquals(C, secondMovement.toNodeId());

        assertPositionPercept(B);
        assertMovingPercept(B, C);

        // Act: complete the remaining segment
        completeActiveMovement();

        // Assert: route completed
        assertEquals(C, runtime.taxi().getCurrentNode());
        assertFalse(runtime.taxi().isMoving());
        assertTrue(runtime.taxi().getActiveMovement().isEmpty());

        assertPositionPercept(C);
        assertNoMovingPercept();
    }
    @Test
    void shouldRejectRouteWithInvalidIntermediateEdge()
            throws Exception {

        // Arrange
        assertTrue(
                runtime.roadNetwork()
                        .findEdge(A, B)
                        .isPresent()
        );

        assertTrue(
                runtime.roadNetwork()
                        .findEdge(B, UNREACHABLE_NODE)
                        .isEmpty()
        );

        Structure action = ASSyntax.parseStructure(
                "follow_route(["
                        + A + ", "
                        + B + ", "
                        + UNREACHABLE_NODE + "])"
        );

        // Act & Assert
        assertActionRejectedWithoutChangingState(
                "taxi",
                action
        );
    }
    @Test
    void shouldRejectRouteStartingFromDifferentNode()
            throws Exception {

        // Arrange
        Structure action = ASSyntax.parseStructure(
                "follow_route([" + B + ", " + C + "])"
        );

        // Act & Assert
        assertActionRejectedWithoutChangingState(
                "taxi",
                action
        );
    }
    @Test
    void shouldRejectRouteActionWhileTaxiIsAlreadyMoving()
            throws Exception {

        // Arrange
        assertTrue(
                runtime.transportationService()
                        .startRoute(List.of(A, B))
        );

        Structure action = ASSyntax.parseStructure(
                "follow_route([" + A + ", " + B + ", " + C + "])"
        );

        // Act & Assert
        assertActionRejectedWithoutChangingState(
                "taxi",
                action
        );
    }

    private void assertActionRejectedWithoutChangingState(
            String agent, Structure action
    ) {

        TaxiSnapshot previousSnapshot = runtime.taxi().getSnapshot();
        Optional<RequestId> previousCompletedRequest =
                runtime.taxi().getLastCompletedRequestId();
        List<Literal> previousPercepts =
                List.copyOf(environment.getPercepts("taxi"));

        boolean result = environment.executeAction(agent, action);

        assertFalse(result);
        assertEquals(previousSnapshot, runtime.taxi().getSnapshot());
        assertEquals(previousCompletedRequest, runtime.taxi().getLastCompletedRequestId());
        assertEquals(previousPercepts, environment.getPercepts("taxi"));
    }

    private void assertPositionPercept(long expectedNode) {

        var positionPercepts = environment.getPercepts("taxi")
                .stream()
                .filter(percept ->
                        percept.getFunctor().equals("position"))
                .toList();

        assertEquals(
                List.of(
                        ASSyntax.createLiteral(
                                "position",
                                ASSyntax.createNumber(expectedNode)
                        )
                ),
                positionPercepts
        );
    }

    private void assertTaxiStatusPercept(String expectedStatus) {

        List<Literal> statusPercepts =
                environment.getPercepts("taxi")
                        .stream()
                        .filter(percept ->
                                "taxi_state".equals(
                                        percept.getFunctor()
                                )
                        )
                        .toList();

        assertEquals(
                List.of(
                        ASSyntax.createLiteral(
                                "taxi_state",
                                ASSyntax.createAtom(expectedStatus)
                        )
                ),
                statusPercepts
        );
    }

    private List<Literal> getCurrentRequestPercepts() {

        return environment.getPercepts("taxi")
                .stream()
                .filter(percept ->
                        "current_request".equals(
                                percept.getFunctor()
                        )
                )
                .toList();
    }

    private void assertCurrentRequestPercept(
            TripRequest request
    ) {

        Literal expected = ASSyntax.createLiteral(
                "current_request",
                ASSyntax.createString(request.requestId().id()),
                ASSyntax.createNumber(request.pickupNodeId()),
                ASSyntax.createNumber(request.destinationNodeId())
        );

        assertEquals(
                List.of(expected),
                getCurrentRequestPercepts()
        );
    }

    private void completeActiveMovement() {

        Movement movement = runtime.taxi()
                .getActiveMovement()
                .orElseThrow();

        runtime.clock().tick(
                (movement.totalDistance() / TAXI_SPEED) * 1.01
        );

        assertFalse(runtime.taxi().isMoving());
    }

    private void assertMovingPercept(long from, long to) {

        Literal expected = ASSyntax.createLiteral(
                "moving",
                ASSyntax.createNumber(from),
                ASSyntax.createNumber(to)
        );

        assertEquals(
                List.of(expected),
                getMovingPercepts()
        );
    }

    private List<Literal> getMovingPercepts() {

        return environment.getPercepts("taxi")
                .stream()
                .filter(percept ->
                        "moving".equals(percept.getFunctor())
                )
                .toList();
    }

    private void assertNoMovingPercept() {

        assertTrue(getMovingPercepts().isEmpty());
    }
}
