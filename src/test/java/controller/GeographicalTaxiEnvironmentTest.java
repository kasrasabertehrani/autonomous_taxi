package controller;


import bootstrap.SimulationBootstrap;
import bootstrap.SimulationRuntime;

import jason.asSyntax.ASSyntax;

import jason.asSyntax.Literal;
import jason.asSyntax.Structure;
import model.city.Node;
import model.request.GeographicalTransportationRequest;
import model.request.RequestId;
import model.taxi.Movement;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;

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
                50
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
                "move_to",
                ASSyntax.createNumber(destination)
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
                runtime.movementService().startMovement(B)
        );

        Movement originalMovement = runtime.taxi()
                .getActiveMovement()
                .orElseThrow();

        Structure action = ASSyntax.createStructure(
                "move_to",
                ASSyntax.createNumber(B)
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
    void shouldRejectMovementFromUnauthorizedAgent() {

        // Arrange
        Structure action = ASSyntax.createStructure(
                "move_to",
                ASSyntax.createNumber(B)
        );

        // Act
        boolean result = environment.executeAction(
                "unknown",
                action
        );

        // Assert
        assertFalse(result);
        assertFalse(runtime.taxi().isMoving());
        assertPositionPercept(A);
    }
    @ParameterizedTest
    @ValueSource(strings = {
            "move_to",
            "move_to(100, 200)",
            "move_to(destination)",
            "move_to(\"destination\")",
            "move_to(100.5)",
            "move_to(X)",
            "unsupported_action(100)"
    })
    void shouldRejectInvalidActions(String actionSource)
            throws Exception {

        // Arrange
        Structure action = ASSyntax.parseStructure(
                actionSource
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
    void shouldExecuteMovementActionAndUpdatePerceptsThroughoutLifecycle() {

        // Arrange
        Structure action = ASSyntax.createStructure(
                "move_to",
                ASSyntax.createNumber(B)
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

        double travelTime =
                movement.totalDistance() / TAXI_SPEED;

        // Act: advance halfway
        runtime.clock().tick(travelTime * 0.5);

        // Verify intermediate state
        assertTrue(runtime.taxi().isMoving());

        assertPositionPercept(A);
        assertMovingPercept(A, B);

        // Act: complete movement
        runtime.clock().tick(travelTime * 0.51);

        // Verify final state
        assertFalse(runtime.taxi().isMoving());
        assertTrue(runtime.taxi().getActiveMovement().isEmpty());

        assertEquals(B, runtime.taxi().getCurrentNode());

        assertPositionPercept(B);
        assertNoMovingPercept();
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
    @ParameterizedTest
    @ValueSource(strings = {
            "accept_request",
            "accept_request(\"request-1\", 100)",
            "accept_request(\"request-1\", 100, 200, 300)",
            "accept_request(123, 100, 200)",
            "accept_request(\"request-1\", pickup, 200)",
            "accept_request(\"request-1\", 100, destination)",
            "accept_request(\"request-1\", 100.5, 200)",
            "accept_request(\"request-1\", 100, 200.5)",
            "accept_request(\"request-1\", X, 200)"
    })
    void shouldRejectMalformedGeographicalRequestActions(
            String actionSource
    ) throws Exception {

        // Arrange
        Structure action = ASSyntax.parseStructure(actionSource);

        // Act
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertFalse(result);
        assertTrue(runtime.taxi().isAvailable());
        assertTrue(runtime.taxi().getCurrentRequest().isEmpty());
        assertFalse(runtime.taxi().hasPassenger());
        assertFalse(runtime.taxi().isMoving());
    }

    @Test
    void shouldRejectRequestAcceptanceFromUnauthorizedAgent() {

        // Arrange
        Structure action = ASSyntax.createStructure(
                "accept_request",
                ASSyntax.createString("request-1"),
                ASSyntax.createNumber(B),
                ASSyntax.createNumber(C)
        );

        // Act
        boolean result = environment.executeAction(
                "unknown",
                action
        );

        // Assert
        assertFalse(result);
        assertTrue(runtime.taxi().isAvailable());
        assertTrue(runtime.taxi().getCurrentRequest().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "invalid-id",
            "customer-1"
    })
    void shouldRejectInvalidRequestIdentifiers(String id) {

        // Arrange
        Structure action = ASSyntax.createStructure(
                "accept_request",
                ASSyntax.createString(id),
                ASSyntax.createNumber(B),
                ASSyntax.createNumber(C)
        );

        // Act
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertFalse(result);
        assertTrue(runtime.taxi().isAvailable());
        assertTrue(runtime.taxi().getCurrentRequest().isEmpty());
    }

    @Test
    void shouldRejectNewRequestWhenTaxiHasAcceptedRequest() {

        // Arrange
        GeographicalTransportationRequest originalRequest =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        B,
                        C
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

    @ParameterizedTest
    @CsvSource({
            "999, 1455212850",
            "2400707716, 999"
    })
    void shouldRejectRequestWithUnknownGeographicalNode(
            long pickup,
            long destination
    ) {

        // Arrange
        assertTrue(
                runtime.roadNetwork().getNode(pickup) == null
                        || runtime.roadNetwork().getNode(destination) == null
        );

        Structure action = ASSyntax.createStructure(
                "accept_request",
                ASSyntax.createString("request-1"),
                ASSyntax.createNumber(pickup),
                ASSyntax.createNumber(destination)
        );

        // Act
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertFalse(result);
        assertTrue(runtime.taxi().isAvailable());
        assertTrue(runtime.taxi().getCurrentRequest().isEmpty());
    }
    @Test
    void shouldRejectPickupActionAtIncorrectNode() {

        // Arrange
        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        B,
                        C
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
    void shouldRejectPickupActionWithUnexpectedArguments() {

        // Arrange
        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        A,
                        C
                );

        assertTrue(runtime.taxi().acceptRequest(request));

        Structure action = ASSyntax.createStructure(
                "pickup",
                ASSyntax.createNumber(A)
        );

        // Act
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertFalse(result);
        assertFalse(runtime.taxi().hasPassenger());
    }
    @Test
    void shouldRejectPickupActionFromUnauthorizedAgent() {

        // Arrange
        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        A,
                        C
                );

        assertTrue(runtime.taxi().acceptRequest(request));

        Structure action = ASSyntax.createStructure("pickup");

        // Act
        boolean result = environment.executeAction("unknown", action);

        // Assert
        assertFalse(result);
        assertFalse(runtime.taxi().hasPassenger());
    }
    @Test
    void shouldRejectDropoffActionAtIncorrectNode() {

        // Arrange
        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        A,
                        B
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
    void shouldRejectDropoffActionWithUnexpectedArguments() {

        // Arrange
        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        A,
                        B
                );

        assertTrue(runtime.taxi().acceptRequest(request));
        assertTrue(runtime.taxi().pickup());

        assertTrue(runtime.taxi().startMovement(
                new Movement(A, B, 100.0, 0.0)
        ));

        assertTrue(runtime.taxi().advanceMovement(
                100.0 / TAXI_SPEED
        ));

        Structure action = ASSyntax.createStructure(
                "dropoff",
                ASSyntax.createNumber(B)
        );

        // Act
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertFalse(result);
        assertTrue(runtime.taxi().hasPassenger());

        assertEquals(
                Optional.of(request),
                runtime.taxi().getCurrentRequest()
        );

        assertTrue(
                runtime.taxi().getLastCompletedRequestId().isEmpty()
        );
    }
    @Test
    void shouldRejectDropoffActionFromUnauthorizedAgent() {

        // Arrange
        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        A,
                        B
                );

        assertTrue(runtime.taxi().acceptRequest(request));
        assertTrue(runtime.taxi().pickup());

        assertTrue(runtime.taxi().startMovement(
                new Movement(A, B, 100.0, 0.0)
        ));

        assertTrue(runtime.taxi().advanceMovement(
                100.0 / TAXI_SPEED
        ));

        Structure action = ASSyntax.createStructure("dropoff");

        // Act
        boolean result = environment.executeAction("unknown", action);

        // Assert
        assertFalse(result);
        assertTrue(runtime.taxi().hasPassenger());

        assertEquals(
                Optional.of(request),
                runtime.taxi().getCurrentRequest()
        );

        assertTrue(
                runtime.taxi().getLastCompletedRequestId().isEmpty()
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
            GeographicalTransportationRequest request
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

    @Test
    void shouldCompleteTransportationLifecycleThroughEnvironment() {

        // Arrange
        RequestId requestId = new RequestId("request-1");

        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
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

        assertEquals(
                Optional.of(request),
                runtime.taxi().getCurrentRequest()
        );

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
                ASSyntax.createStructure(
                        "move_to",
                        ASSyntax.createNumber(B)
                )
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
                "taxi",
                ASSyntax.createStructure("pickup")
        ));

        assertTrue(runtime.taxi().hasPassenger());
        assertFalse(runtime.taxi().isAvailable());
        assertFalse(runtime.taxi().isMoving());

        assertEquals(
                Optional.of(request),
                runtime.taxi().getCurrentRequest()
        );

        assertPositionPercept(B);
        assertTaxiStatusPercept("transporting");
        assertCurrentRequestPercept(request);
        assertNoMovingPercept();

        // 5. Travel towards destination
        assertTrue(environment.executeAction(
                "taxi",
                ASSyntax.createStructure(
                        "move_to",
                        ASSyntax.createNumber(C)
                )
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
                "taxi",
                ASSyntax.createStructure("dropoff")
        ));

        // 7. Verify final domain state
        assertEquals(C, runtime.taxi().getCurrentNode());

        assertTrue(runtime.taxi().isAvailable());
        assertFalse(runtime.taxi().hasPassenger());
        assertFalse(runtime.taxi().isMoving());

        assertTrue(runtime.taxi().getCurrentRequest().isEmpty());
        assertTrue(runtime.taxi().getActiveMovement().isEmpty());

        assertEquals(
                Optional.of(requestId),
                runtime.taxi().getLastCompletedRequestId()
        );

        // Verify final environmental percepts
        assertPositionPercept(C);
        assertTaxiStatusPercept("available");
        assertTrue(getCurrentRequestPercepts().isEmpty());
        assertNoMovingPercept();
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
                        "move_to",
                        ASSyntax.createNumber(B)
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
}
