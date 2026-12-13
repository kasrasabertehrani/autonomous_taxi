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
    void shouldProvideInitialNodeAsPositionPercept() {

        assertPositionPercept(A);
    }

    @Test
    void shouldNotProvideTaxiPerceptsToUnrelatedAgent() {

        assertTrue(
                environment.getPercepts("unknown").isEmpty()
        );
    }

    @Test
    void shouldPreserveLastReachedNodeDuringMovement() {

        // Arrange
        assertTrue(
                runtime.movementService().startMovement(B)
        );

        Movement movement = runtime.taxi()
                .getActiveMovement()
                .orElseThrow();

        double travelTime =
                movement.totalDistance() / TAXI_SPEED;

        // Act
        runtime.clock().tick(travelTime * 0.5);

        // Assert
        assertTrue(runtime.taxi().isMoving());

        assertPositionPercept(A);
    }

    @Test
    void shouldUpdatePositionPerceptAfterArrival() {

        // Arrange
        assertTrue(
                runtime.movementService().startMovement(B)
        );

        Movement movement = runtime.taxi()
                .getActiveMovement()
                .orElseThrow();

        double travelTime =
                movement.totalDistance() / TAXI_SPEED;

        // Act
        runtime.clock().tick(travelTime * 1.01);

        // Assert
        assertFalse(runtime.taxi().isMoving());

        assertPositionPercept(B);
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
    void shouldStartMovementWhenMoveToActionIsExecuted() {

        // Arrange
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
        assertTrue(result);
        assertTrue(runtime.taxi().isMoving());

        Movement movement = runtime.taxi()
                .getActiveMovement()
                .orElseThrow();

        assertEquals(A, movement.fromNodeId());
        assertEquals(B, movement.toNodeId());

        assertPositionPercept(A);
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
    void shouldProvideMovementPerceptWhenTaxiIsMoving() {

        // Arrange
        Structure action = ASSyntax.createStructure(
                "move_to",
                ASSyntax.createNumber(B)
        );

        // Act
        assertTrue(
                environment.executeAction("taxi", action)
        );

        // Assert
        var expectedPercept = ASSyntax.createLiteral(
                "moving",
                ASSyntax.createNumber(A),
                ASSyntax.createNumber(B)
        );

        assertTrue(
                environment.getPercepts("taxi")
                        .contains(expectedPercept)
        );

        assertPositionPercept(A);
    }
    @Test
    void shouldUpdatePerceptsThroughoutMovementLifecycle() {

        // Arrange
        Structure action = ASSyntax.createStructure(
                "move_to",
                ASSyntax.createNumber(B)
        );

        // Assert initial state
        assertPositionPercept(A);
        assertNoMovementPercept();

        // Act: initiate movement
        assertTrue(environment.executeAction("taxi", action));

        Movement movement = runtime.taxi()
                .getActiveMovement()
                .orElseThrow();

        double travelTime =
                movement.totalDistance() / TAXI_SPEED;

        // Assert movement initiation
        assertPositionPercept(A);
        assertMovementPercept(A, B);

        // Act: advance halfway
        runtime.clock().tick(travelTime * 0.5);

        // Assert intermediate state
        assertPositionPercept(A);
        assertMovementPercept(A, B);

        // Act: complete movement
        runtime.clock().tick(travelTime * 0.51);

        // Assert final state
        assertPositionPercept(B);
        assertNoMovementPercept();
    }
    private void assertMovementPercept(long from, long to) {

        var movementPercepts = environment.getPercepts("taxi")
                .stream()
                .filter(percept ->
                        percept.getFunctor().equals("moving"))
                .toList();

        assertEquals(
                List.of(
                        ASSyntax.createLiteral(
                                "moving",
                                ASSyntax.createNumber(from),
                                ASSyntax.createNumber(to)
                        )
                ),
                movementPercepts
        );
    }
    private void assertNoMovementPercept() {

        assertTrue(
                environment.getPercepts("taxi")
                        .stream()
                        .noneMatch(percept ->
                                percept.getFunctor().equals("moving"))
        );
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

    @Test
    void shouldAcceptGeographicalTransportationRequest() {

        // Arrange
        Structure action = ASSyntax.createStructure(
                "accept_request",
                ASSyntax.createString("request-1"),
                ASSyntax.createNumber(B),
                ASSyntax.createNumber(C)
        );

        GeographicalTransportationRequest expectedRequest =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        B,
                        C
                );

        // Act
        boolean result = environment.executeAction(
                "taxi",
                action
        );

        // Assert
        assertTrue(result);

        assertEquals(
                Optional.of(expectedRequest),
                runtime.taxi().getCurrentRequest()
        );

        assertFalse(runtime.taxi().isAvailable());
        assertFalse(runtime.taxi().hasPassenger());
        assertFalse(runtime.taxi().isMoving());

        assertPositionPercept(A);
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
    void shouldPickUpPassengerThroughEnvironmentAction() {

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
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertTrue(result);
        assertTrue(runtime.taxi().hasPassenger());
        assertFalse(runtime.taxi().isAvailable());

        assertEquals(
                Optional.of(request),
                runtime.taxi().getCurrentRequest()
        );

        assertPositionPercept(A);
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
    void shouldDropOffPassengerThroughEnvironmentAction() {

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
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertTrue(result);
        assertFalse(runtime.taxi().hasPassenger());
        assertTrue(runtime.taxi().isAvailable());
        assertTrue(runtime.taxi().getCurrentRequest().isEmpty());

        assertEquals(
                Optional.of(request.requestId()),
                runtime.taxi().getLastCompletedRequestId()
        );

        assertPositionPercept(B);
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
    @Test
    void shouldPerceiveTaxiAsAvailableInitially() {

        assertTaxiStatusPercept("available");
    }
    @Test
    void shouldPerceiveTaxiAsGoingToPickupAfterAcceptingRequest() {

        // Arrange
        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        B,
                        C
                );

        // Act
        assertTrue(runtime.taxi().acceptRequest(request));

        // Assert
        assertTaxiStatusPercept("going_to_pickup");
    }
    @Test
    void shouldPerceiveTaxiAsTransportingAfterPickup() {

        // Arrange
        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        A,
                        B
                );

        assertTrue(runtime.taxi().acceptRequest(request));

        // Act
        assertTrue(runtime.taxi().pickup());

        // Assert
        assertTaxiStatusPercept("transporting");
    }
    @Test
    void shouldPerceiveTaxiAsAvailableAfterDropoff() {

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
                (100.0 / TAXI_SPEED) * 1.01
        ));

        // Act
        assertTrue(runtime.taxi().dropOff());

        // Assert
        assertTaxiStatusPercept("available");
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
    @Test
    void shouldNotPerceiveCurrentRequestInitially() {

        assertTrue(getCurrentRequestPercepts().isEmpty());
    }
    @Test
    void shouldPerceiveCurrentRequestAfterAcceptance() {

        // Arrange
        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        B,
                        C
                );

        // Act
        assertTrue(runtime.taxi().acceptRequest(request));

        // Assert
        assertCurrentRequestPercept(request);
    }
    @Test
    void shouldPreserveCurrentRequestPerceptAfterPickup() {

        // Arrange
        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        A,
                        B
                );

        assertTrue(runtime.taxi().acceptRequest(request));

        // Act
        assertTrue(runtime.taxi().pickup());

        // Assert
        assertCurrentRequestPercept(request);
        assertTaxiStatusPercept("transporting");
    }
    @Test
    void shouldRemoveCurrentRequestPerceptAfterDropoff() {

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
                (100.0 / TAXI_SPEED) * 1.01
        ));

        assertCurrentRequestPercept(request);

        // Act
        assertTrue(runtime.taxi().dropOff());

        // Assert
        assertTrue(getCurrentRequestPercepts().isEmpty());
        assertTaxiStatusPercept("available");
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
        assertPositionPercept(A);
        assertTaxiStatusPercept("available");
        assertTrue(getCurrentRequestPercepts().isEmpty());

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

        assertTaxiStatusPercept("going_to_pickup");
        assertCurrentRequestPercept(request);
        assertPositionPercept(A);

        // 3. Travel towards pickup node
        assertTrue(environment.executeAction(
                "taxi",
                ASSyntax.createStructure(
                        "move_to",
                        ASSyntax.createNumber(B)
                )
        ));

        assertTrue(runtime.taxi().isMoving());

        assertMovingPercept(A, B);
        assertPositionPercept(A);
        assertTaxiStatusPercept("going_to_pickup");

        completeActiveMovement();

        assertPositionPercept(B);
        assertFalse(runtime.taxi().isMoving());
        assertNoMovingPercept();

        // 4. Pick up passenger
        assertTrue(environment.executeAction(
                "taxi",
                ASSyntax.createStructure("pickup")
        ));

        assertTaxiStatusPercept("transporting");
        assertCurrentRequestPercept(request);
        assertTrue(runtime.taxi().hasPassenger());

        // 5. Travel towards destination
        assertTrue(environment.executeAction(
                "taxi",
                ASSyntax.createStructure(
                        "move_to",
                        ASSyntax.createNumber(C)
                )
        ));

        assertMovingPercept(B, C);
        assertTaxiStatusPercept("transporting");
        assertCurrentRequestPercept(request);

        completeActiveMovement();

        assertPositionPercept(C);
        assertFalse(runtime.taxi().isMoving());
        assertNoMovingPercept();

        // 6. Drop off passenger
        assertTrue(environment.executeAction(
                "taxi",
                ASSyntax.createStructure("dropoff")
        ));

        // 7. Verify final environmental state
        assertPositionPercept(C);
        assertTaxiStatusPercept("available");
        assertTrue(getCurrentRequestPercepts().isEmpty());
        assertNoMovingPercept();

        // Verify actual domain state
        assertTrue(runtime.taxi().isAvailable());
        assertFalse(runtime.taxi().hasPassenger());
        assertTrue(runtime.taxi().getCurrentRequest().isEmpty());

        assertEquals(
                Optional.of(requestId),
                runtime.taxi().getLastCompletedRequestId()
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
    @Test
    void shouldRejectRequestWithUnreachablePickupNode() {

        // Arrange
        assertNotNull(
                runtime.roadNetwork().getNode(UNREACHABLE_NODE)
        );

        assertTrue(
                runtime.aStar()
                        .findPath(A, UNREACHABLE_NODE)
                        .isEmpty()
        );

        assertFalse(
                runtime.aStar()
                        .findPath(UNREACHABLE_NODE, C)
                        .isEmpty()
        );

        Structure action = ASSyntax.createStructure(
                "accept_request",
                ASSyntax.createString("request-1"),
                ASSyntax.createNumber(UNREACHABLE_NODE),
                ASSyntax.createNumber(C)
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
    void shouldAcceptRequestWithMultiSegmentRouteToPickup() {

        // Arrange
        assertTrue(
                runtime.roadNetwork().findEdge(A, C).isEmpty()
        );

        assertFalse(
                runtime.aStar().findPath(A, C).isEmpty()
        );

        assertFalse(
                runtime.aStar().findPath(C, B).isEmpty()
        );

        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        C,
                        B
                );

        Structure action = ASSyntax.createStructure(
                "accept_request",
                ASSyntax.createString("request-1"),
                ASSyntax.createNumber(C),
                ASSyntax.createNumber(B)
        );

        // Act
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertTrue(result);
        assertCurrentRequestPercept(request);
        assertTaxiStatusPercept("going_to_pickup");

        assertFalse(runtime.taxi().isMoving());
        assertPositionPercept(A);
    }
    @Test
    void shouldAcceptRequestWhenAlreadyAtPickupNode() {

        // Arrange
        GeographicalTransportationRequest request =
                new GeographicalTransportationRequest(
                        new RequestId("request-1"),
                        A,
                        B
                );

        Structure action = ASSyntax.createStructure(
                "accept_request",
                ASSyntax.createString("request-1"),
                ASSyntax.createNumber(A),
                ASSyntax.createNumber(B)
        );

        // Act
        boolean result = environment.executeAction("taxi", action);

        // Assert
        assertTrue(result);
        assertCurrentRequestPercept(request);
        assertTaxiStatusPercept("going_to_pickup");

        assertFalse(runtime.taxi().isMoving());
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
