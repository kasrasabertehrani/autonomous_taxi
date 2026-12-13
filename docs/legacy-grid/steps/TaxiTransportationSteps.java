package model;

import application.TaxiRequestDispatcher;
import application.TaxiRequestService;
import controller.JasonTaxiRequestDispatcher;
import controller.JasonTestRunner;
import controller.TaxiEnvironment;
import io.cucumber.java.en.And;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import jason.asSemantics.Intention;
import jason.asSemantics.Unifier;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.asSyntax.Structure;
import jason.asSyntax.Trigger;
import jason.environment.grid.Location;
import model.city.CityModel;
import model.request.CancellationRequest;
import model.request.RequestId;
import model.request.TransportationRequest;
import model.taxi.Taxi;
import io.cucumber.java.After;


import java.time.Duration;
import java.util.Iterator;
import java.util.Optional;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public class TaxiTransportationSteps {
    private CityModel city;
    private Taxi taxi;
    private TransportationRequest request;
    private JasonTestRunner runner;
    private boolean dropOffResult;
    private boolean cancellationResult;


    private TransportationRequest originalRequest;
    private TransportationRequest otherRequest;
    private TaxiRequestDispatcher dispatcher;
    private boolean submissionResult;
    private TransportationRequest secondRequest;



    @Given("an available taxi located at coordinates {int} and {int}")
    public void anAvailableTaxiLocatedAt(int x, int y) {

        city = new CityModel(new Location(x, y));
        taxi = new Taxi(0L);

        assertTrue(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
        assertTrue(taxi.getCurrentRequest().isEmpty());
    }

    @And("a transportation request from coordinates {int} and {int} to {int} and {int}")
    public void aTransportationRequest(int px, int py, int dx, int dy) {

        request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(px, py),
                new Location(dx, dy)
        );
    }

    @When("the transportation request is submitted")
    public void theTransportationRequestIsSubmitted()
            throws Exception {

        startTaxiAgent();

        TaxiRequestService service = new TaxiRequestService(
                city,
                new JasonTaxiRequestDispatcher(),
                taxi
        );

        assertTrue(service.processRequest(request));
    }



    @Given("a taxi with an accepted transportation request")
    public void aTaxiWithAnAcceptedTransportationRequest() {

        city = new CityModel(new Location(4, 1));
        taxi = new Taxi(0L);

        originalRequest = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        assertTrue(taxi.acceptRequest(originalRequest));
    }

    @And("another transportation request")
    public void anotherTransportationRequest() {

        otherRequest = new TransportationRequest(
                new RequestId("request-2"),
                new Location(3, 4),
                new Location(9, 1)
        );
    }

    @When("the other transportation request is submitted")
    public void theOtherTransportationRequestIsSubmitted() {

        dispatcher = mock(TaxiRequestDispatcher.class);

        when(dispatcher.dispatch(otherRequest)).thenReturn(true);

        TaxiRequestService service =
                new TaxiRequestService(city, dispatcher, taxi);

        submissionResult = service.processRequest(otherRequest);
    }

    @Then("the other transportation request should not be dispatched to the taxi")
    public void theOtherRequestShouldNotBeDispatched() {

        assertFalse(submissionResult);
        verifyNoInteractions(dispatcher);
    }

    @And("the taxi should retain its original transportation request")
    public void theTaxiShouldRetainItsOriginalRequest() {

        assertEquals(
                Optional.of(originalRequest),
                taxi.getCurrentRequest()
        );
    }
    @And("the taxi should remain committed to the original request without a passenger")
    public void theTaxiShouldRemainCommittedWithoutPassenger() {
        assertFalse(taxi.isAvailable());
        assertFalse(taxi.hasPassenger());
        assertEquals(Optional.of(originalRequest), taxi.getCurrentRequest());
    }


    @And("the taxi should retain its assigned transportation request")
    public void theTaxiShouldRetainItsAssignedRequest() {

        assertEquals(
                Optional.of(request),
                taxi.getCurrentRequest()
        );
    }

    @When("the taxi drops off the passenger")
    @When("the taxi attempts to drop off the passenger")
    @When("the taxi attempts to drop off a passenger")
    public void theTaxiDropsOffThePassenger() {

        TaxiEnvironment environment =
                new TaxiEnvironment(city, taxi);

        Structure action = ASSyntax.createStructure("dropoff");

        dropOffResult = environment.executeAction("taxi", action);
    }
    @Then("the taxi should have no assigned transportation request")
    public void theTaxiShouldHaveNoAssignedRequest() {

        assertTrue(taxi.getCurrentRequest().isEmpty());
    }
    @And("the taxi should become available")
    public void theTaxiShouldBecomeAvailable() {

        assertTrue(taxi.isAvailable());
    }
    @Then("the drop-off should be rejected")
    public void theDropOffShouldBeRejected() {

        assertFalse(dropOffResult);
    }

    @And("the taxi is transporting a passenger whose destination is at coordinates {int} and {int}")
    public void theTaxiIsTransportingAPassengerWhoseDestinationIsAtCoordinatesAnd(
            int dx, int dy
    ) {
        request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(dx, dy)
        );

        assertTrue(taxi.acceptRequest(request));
        assertTrue(taxi.pickup(request.pickup()));
    }

    @And("the taxi should still be transporting the passenger")
    public void theTaxiShouldStillBeTransportingThePassenger() {
        assertTrue(taxi.hasPassenger());
        assertFalse(taxi.isAvailable());
    }

    @And("the taxi should remain available")
    public void theTaxiShouldRemainAvailable() {
        assertTrue(taxi.isAvailable());
        assertTrue(taxi.getCurrentRequest().isEmpty());
    }

    @Then("the taxi should eventually complete the transportation request")
    public void theTaxiShouldEventuallyCompleteTheTransportationRequest() {

        await()
                .atMost(Duration.ofSeconds(20))
                .untilAsserted(() ->
                        assertEquals(
                                Optional.of(request.requestId()),
                                taxi.getLastCompletedRequestId()
                        )
                );
    }

    @And("the taxi should be at the requested destination")
    public void theTaxiShouldBeAtTheRequestedDestination() {

        assertEquals(
                request.destination(),
                city.getTaxiLocation()
        );
    }
    @When("another transportation request from coordinates {int} and {int} to {int} and {int} is submitted")
    public void anotherTransportationRequestIsSubmitted(
            int px, int py, int dx, int dy
    ) {
        secondRequest = new TransportationRequest(
                new RequestId("request-2"),
                new Location(px, py),
                new Location(dx, dy)
        );

        assertTrue(taxi.isAvailable());

        TaxiRequestService service = new TaxiRequestService(
                city,
                new JasonTaxiRequestDispatcher(),
                taxi
        );

        assertTrue(service.processRequest(secondRequest));
    }
    @Then("the taxi should eventually complete the second transportation request")
    public void theTaxiShouldEventuallyCompleteTheSecondTransportationRequest() {

        await()
                .atMost(Duration.ofSeconds(30))
                .untilAsserted(() ->
                        assertEquals(
                                Optional.of(secondRequest.requestId()),
                                taxi.getLastCompletedRequestId()
                        )
                );
    }
    @And("the taxi should be at the second requested destination")
    public void theTaxiShouldBeAtTheSecondRequestedDestination() {

        assertEquals(
                secondRequest.destination(),
                city.getTaxiLocation()
        );
    }

    @Then("the taxi agent should eventually believe it is {word} for the current request")
    public void theTaxiAgentShouldEventuallyBelieveItsCurrentState(
            String status
    ) {
        Literal belief = ASSyntax.createLiteral(
                "taxi_state",
                ASSyntax.createAtom(status),
                ASSyntax.createString(request.requestId().id())
        );

        belief.addSource(ASSyntax.createAtom("self"));

        await()
                .atMost(Duration.ofSeconds(20))
                .untilAsserted(() ->
                        assertTrue(agentBelieves(belief))
                );
    }

    @And("the taxi agent should eventually believe it is available")
    public void theTaxiAgentShouldEventuallyBelieveItIsAvailable() {

        Literal belief = ASSyntax.createLiteral(
                "taxi_state",
                ASSyntax.createAtom("available"),
                ASSyntax.createAtom("none")
        );

        belief.addSource(ASSyntax.createAtom("self"));

        await()
                .atMost(Duration.ofSeconds(10))
                .untilAsserted(() ->
                        assertTrue(agentBelieves(belief))
                );
    }

    @When("the taxi agent receives a cancellation while going towards pickup")
    public void theTaxiAgentReceivesCancellationBeforePickup() {

        Literal belief = ASSyntax.createLiteral(
                "taxi_state",
                ASSyntax.createAtom("going_to_pickup"),
                ASSyntax.createString(request.requestId().id())
        );

        belief.addSource(ASSyntax.createAtom("self"));

        await()
                .atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> {
                    assertTrue(agentBelieves(belief));
                    assertEquals(
                            Optional.of(request),
                            taxi.getCurrentRequest()
                    );
                    assertFalse(taxi.hasPassenger());
                });

        CancellationRequest cancellation =
                new CancellationRequest(request.requestId());

        TaxiRequestService service = new TaxiRequestService(
                city,
                new JasonTaxiRequestDispatcher(),
                taxi
        );

        assertTrue(service.processCancellation(cancellation));
    }
    @And("the taxi should not be carrying a passenger")
    public void theTaxiShouldNotBeCarryingAPassenger() {
        assertFalse(taxi.hasPassenger());
    }
    @And("the transportation request should not be recorded as completed")
    public void theTransportationRequestShouldNotBeRecordedAsCompleted() {
        assertNotEquals(
                Optional.of(request.requestId()),
                taxi.getLastCompletedRequestId()
        );
    }

    @And("the taxi agent should no longer pursue the transportation intention")
    public void theTaxiAgentShouldNoLongerPursueTransportation()
            throws Exception {

        Trigger trigger = ASSyntax.parseTrigger(
                "+!serve_request(\""
                        + request.requestId().id()
                        + "\",_,_,_,_)"
        );

        await()
                .atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> {

                    var circumstance = runner.getAg("taxi")
                            .getTS()
                            .getC();

                    Iterator<Intention> intentions =
                            circumstance.getAllIntentions();

                    while (intentions.hasNext()) {
                        Intention intention = intentions.next();

                        assertFalse(
                                intention.hasTrigger(trigger, new Unifier()),
                                "Cancelled transportation intention still exists"
                        );
                    }
                });
    }

    private boolean agentBelieves(Literal belief) {
        return runner.getAg("taxi")
                .getTS()
                .getAg()
                .believes(belief, new Unifier());
    }

    @When("the taxi agent receives a cancellation while transporting the passenger")
    public void theTaxiAgentReceivesCancellationDuringTransportation() {

        Literal belief = ASSyntax.createLiteral(
                "taxi_state",
                ASSyntax.createAtom("transporting"),
                ASSyntax.createString(request.requestId().id())
        );

        belief.addSource(ASSyntax.createAtom("self"));

        await()
                .atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> {
                    assertTrue(agentBelieves(belief));
                    assertTrue(taxi.hasPassenger());
                    assertEquals(
                            Optional.of(request),
                            taxi.getCurrentRequest()
                    );
                });

        CancellationRequest cancellation =
                new CancellationRequest(request.requestId());

        TaxiRequestService service = new TaxiRequestService(
                city,
                new JasonTaxiRequestDispatcher(),
                taxi
        );

        assertTrue(service.processCancellation(cancellation));
    }

    private void startTaxiAgent() throws Exception {

        TaxiEnvironment environment =
                new TaxiEnvironment(city, taxi);

        runner = new JasonTestRunner(environment);

        int result = runner.init(new String[]{
                "src/test/resources/navigation_test.mas2j",
                "--no-net"
        });

        assertEquals(0, result);

        runner.create();

        System.out.println(
                "Created agents: " + runner.getAgs().keySet()
        );

        assertNotNull(
                runner.getAg("taxi"),
                "Jason failed to create the taxi agent"
        );

        runner.start();
    }
    private void submitCancellation(RequestId requestId) {

        CancellationRequest cancellation =
                new CancellationRequest(requestId);

        TaxiRequestService service = new TaxiRequestService(
                city,
                new JasonTaxiRequestDispatcher(),
                taxi
        );

        cancellationResult = service.processCancellation(cancellation);
    }

    @When("the taxi receives a cancellation for request {string}")
    public void theTaxiReceivesCancellationForRequest(String id)
            throws Exception {

        if (runner == null) {
            startTaxiAgent();
        }

        theTaxiAgentShouldEventuallyBelieveItIsAvailable();

        submitCancellation(new RequestId(id));
    }

    @When("the taxi receives a cancellation for an unrelated request while committed")
    public void theTaxiReceivesUnrelatedCancellation() {

        theTaxiAgentShouldEventuallyBelieveItsCurrentState(
                "going_to_pickup"
        );

        assertEquals(
                Optional.of(request),
                taxi.getCurrentRequest()
        );

        submitCancellation(new RequestId("request-999"));
    }

    @When("the taxi receives a cancellation for the completed request")
    public void theTaxiReceivesCancellationForCompletedRequest() {

        theTaxiAgentShouldEventuallyBelieveItIsAvailable();

        assertTrue(taxi.isAvailable());

        assertEquals(
                Optional.of(request.requestId()),
                taxi.getLastCompletedRequestId()
        );

        submitCancellation(request.requestId());
    }
    @Then("the cancellation should not be dispatched to the taxi")
    public void theCancellationShouldNotBeDispatched() {
        assertFalse(cancellationResult);
    }
    @And("the transportation request should remain recorded as completed")
    public void theTransportationRequestShouldRemainRecordedAsCompleted() {
        assertEquals(
                Optional.of(request.requestId()),
                taxi.getLastCompletedRequestId()
        );
    }

    @After
    public void tearDown() {

        if (runner != null) {
            try {
                runner.close();
            } finally {
                runner = null;
            }
        }
    }
}
