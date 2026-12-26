package integration.agent;

import integration.support.JasonIntegrationFixture;

import infra.bootstrap.SimulationBootstrap;
import infra.bootstrap.SimulationRuntime;

import jason.asSemantics.Message;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.asSyntax.Term;
import jason.infra.local.LocalAgArch;

import model.network.Route;
import model.network.RouteSegment;
import model.demand.DemandSchedule;
import model.demand.ScheduledRequest;
import model.taxi.Taxi;
import model.trip.RequestId;
import model.trip.TripRequest;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;
import static integration.support.SimulationTestDefaults.DEFAULT_FARE_POLICY;

class CustomerSelectionIntegrationTest extends JasonIntegrationFixture {

    private static final String CONFIG =
            "src/test/resources/customer_selection_test.mas2j";

    private static final String MAP_RESOURCE =
            "/filtered_map.osm";

    private static final long A = 9168219141L;
    private static final long B = 2400707716L;
    private static final long C = 1455212850L;

    private static final double TAXI_SPEED = 10.0;
    private static final long TICK_INTERVAL = 100L;
    private static final double TIMER_DEADLINE = 10.0;

    private static final Duration TIMEOUT =
            Duration.ofSeconds(5);

    @Test
    void shouldWaitForFirstRequestWithoutStartingTimer()
            throws Exception {

        try (SimulationRuntime runtime =
                     createCollectionRuntime();

             var runner = createRunner(runtime)) {

            LocalAgArch taxi = startAgent(runner, CONFIG);

            awaitReadyAgent(taxi);

            // Advance beyond the configured deadline
            // without submitting any requests.
            runtime.clock().tick(30.0);

            assertTrue(runtime.timerService().isReady());
            assertFalse(runtime.timerService().isRunning());

            assertTrue(agentBelieves(
                    taxi,
                    ASSyntax.parseLiteral(
                            "collection_state(ready)"
                    )
            ));

            assertFalse(agentBelieves(
                    taxi,
                    ASSyntax.parseLiteral(
                            "collection_completed(_)"
                    )
            ));
        }
    }

    @Test
    void shouldStartTimerUponReceivingFirstRequest()
            throws Exception {

        try (SimulationRuntime runtime =
                     createCollectionRuntime();

             var runner = createRunner(runtime)) {

            // Arrange
            LocalAgArch taxi = startAgent(runner, CONFIG);

            awaitReadyAgent(taxi);

            TripRequest request =
                    createRequest("request-1");

            // Act
            assertTrue(
                    runtime.requestService()
                            .processRequest(request)
            );

            // Assert
            await()
                    .atMost(TIMEOUT)
                    .until(() ->
                            runtime.timerService().isRunning()
                                    && agentBelieves(
                                    taxi,
                                    collectionState("collecting")
                            )
                                    && agentBelieves(
                                    taxi,
                                    requestBelief("request-1")
                            )
                    );

            assertTrue(runtime.taxi().isAvailable());

            assertTrue(
                    runtime.taxi()
                            .getCurrentRequest()
                            .isEmpty()
            );
        }
    }

    @Test
    void shouldCollectRequestsUntilDeadlineRegardlessOfCount()
            throws Exception {

        // Arrange
        DemandSchedule schedule = new DemandSchedule(
                List.of(
                        new ScheduledRequest(
                                5.0,
                                createRequest("request-1")
                        ),
                        new ScheduledRequest(
                                8.0,
                                createRequest("request-2")
                        ),
                        new ScheduledRequest(
                                11.0,
                                createRequest("request-3")
                        ),
                        new ScheduledRequest(
                                15.0,
                                createRequest("request-4")
                        )
                )
        );

        try (SimulationRuntime runtime =
                     createCollectionRuntime(schedule);

             var runner = createRunner(runtime)) {

            LocalAgArch taxi = startAgent(runner, CONFIG);

            awaitReadyAgent(taxi);

            // Before the first request
            runtime.clock().tick(4.0);

            assertTrue(runtime.timerService().isReady());

            // First request arrives at t = 5
            runtime.clock().tick(1.0);

            await()
                    .atMost(TIMEOUT)
                    .until(() ->
                            runtime.timerService().isRunning()
                                    && agentBelieves(
                                    taxi,
                                    collectionState("collecting")
                            )
                                    && agentBelieves(
                                    taxi,
                                    requestBelief("request-1")
                            )
                    );

            // Second request arrives at t = 8
            runtime.clock().tick(3.0);

            await()
                    .atMost(TIMEOUT)
                    .until(() -> agentBelieves(
                            taxi,
                            requestBelief("request-2")
                    ));

            // Third request arrives at t = 11
            runtime.clock().tick(3.0);

            await()
                    .atMost(TIMEOUT)
                    .until(() -> agentBelieves(
                            taxi,
                            requestBelief("request-3")
                    ));

            // Three requests must not close the window
            assertTrue(runtime.timerService().isRunning());

            assertFalse(agentBelieves(
                    taxi,
                    ASSyntax.parseLiteral(
                            "collection_completed(_)"
                    )
            ));

            // Advance to t = 14
            runtime.clock().tick(3.0);

            assertTrue(runtime.timerService().isRunning());

            // Deadline reached at t = 15
            // The fourth request must not be admitted.
            runtime.clock().tick(1.0);

            await()
                    .atMost(TIMEOUT)
                    .until(() ->
                            runtime.timerService().isCompleted()
                                    && agentBelieves(
                                    taxi,
                                    collectionState("selection_ready")
                            )
                                    && hasThreeCollectedRequests(taxi)
                    );

            // The request arriving at the deadline was rejected
            assertFalse(agentBelieves(
                    taxi,
                    requestBelief("request-4")
            ));

            // Selection has not been implemented yet
            assertTrue(runtime.taxi().isAvailable());

            assertTrue(
                    runtime.taxi()
                            .getCurrentRequest()
                            .isEmpty()
            );
        }
    }

    @Test
    void shouldSupportConsecutiveCollectionCycles()
            throws Exception {

        // Arrange
        try (SimulationRuntime runtime =
                     createCollectionRuntime();

             var runner = createRunner(runtime)) {

            LocalAgArch taxi = startAgent(runner, CONFIG);

            awaitReadyAgent(taxi);

            TripRequest firstRequest =
                    createRequest("request-1");

            TripRequest secondRequest =
                    createRequest("request-2");

            // 1. First collection cycle

            assertTrue(
                    runtime.requestService()
                            .processRequest(firstRequest)
            );

            await()
                    .atMost(TIMEOUT)
                    .until(() ->
                            runtime.timerService().isRunning()
                                    && agentBelieves(
                                    taxi,
                                    collectionState("collecting")
                            )
                    );

            // Wait for the automatically generated estimate
            awaitRequestEstimates(taxi, firstRequest);

            // Complete the first collection window
            runtime.clock().tick(TIMER_DEADLINE);

            await()
                    .atMost(TIMEOUT)
                    .until(() -> agentBelieves(
                            taxi,
                            completedBatch("request-1")
                    ));

            assertTrue(runtime.timerService().isCompleted());

            // 2. Simulate completion of customer selection
            // and execution of the selected journey

            taxi.receiveMsg(
                    new Message(
                            "tell",
                            "test_driver",
                            "taxi",
                            ASSyntax.createLiteral(
                                    "selection_finished"
                            )
                    )
            );

            Literal anyCompletedCollection =
                    ASSyntax.parseLiteral(
                            "collection_completed(_)"
                    );

            Literal expirationNotification =
                    ASSyntax.parseLiteral(
                            "timer_expired[source(timer_service)]"
                    );

            Literal anyEstimate =
                    ASSyntax.parseLiteral(
                            "request_estimate(_, _, _)"
                    );

            // 3. Verify that the first collection has been reset

            await()
                    .atMost(TIMEOUT)
                    .until(() ->
                            runtime.timerService().isReady()
                                    && agentBelieves(
                                    taxi,
                                    collectionState("ready")
                            )
                                    && !agentBelieves(
                                    taxi,
                                    requestBelief("request-1")
                            )
                                    && !agentBelieves(
                                    taxi,
                                    anyCompletedCollection
                            )
                                    && !agentBelieves(
                                    taxi,
                                    expirationNotification
                            )
                                    && !agentBelieves(
                                    taxi,
                                    anyEstimate
                            )
                    );

            // 4. Wait without receiving requests

            runtime.clock().tick(30.0);

            assertTrue(runtime.timerService().isReady());

            // 5. Second collection cycle

            assertTrue(
                    runtime.requestService()
                            .processRequest(secondRequest)
            );

            await()
                    .atMost(TIMEOUT)
                    .until(() ->
                            runtime.timerService().isRunning()
                                    && agentBelieves(
                                    taxi,
                                    collectionState("collecting")
                            )
                    );

            // Wait for the new automatically generated estimate
            awaitRequestEstimates(taxi, secondRequest);

            // Complete the second collection window
            runtime.clock().tick(TIMER_DEADLINE);

            await()
                    .atMost(TIMEOUT)
                    .until(() -> agentBelieves(
                            taxi,
                            completedBatch("request-2")
                    ));

            // 6. Verify independence of collection cycles

            assertTrue(runtime.timerService().isCompleted());

            assertFalse(agentBelieves(
                    taxi,
                    requestBelief("request-1")
            ));

            assertFalse(agentBelieves(
                    taxi,
                    ASSyntax.parseLiteral(
                            "request_estimate(\"request-1\", _, _)"
                    )
            ));

            assertTrue(agentBelieves(
                    taxi,
                    ASSyntax.parseLiteral(
                            "request_estimate(\"request-2\", _, _)"
                    )
            ));
        }
    }

    // Runtime helpers

    private SimulationRuntime createCollectionRuntime()
            throws Exception {

        return createCollectionRuntime(
                new DemandSchedule(List.of())
        );
    }

    private SimulationRuntime createCollectionRuntime(
            DemandSchedule schedule
    ) throws Exception {

        return new SimulationBootstrap()
                .withTripEstimation()
                .initialize(
                        MAP_RESOURCE,
                        A,
                        TAXI_SPEED,
                        TICK_INTERVAL,
                        TIMER_DEADLINE,
                        DEFAULT_FARE_POLICY,
                        () -> schedule
                );
    }

    // Agent helpers

    private void awaitReadyAgent(LocalAgArch taxi) {

        Literal position = ASSyntax.createLiteral(
                "position",
                ASSyntax.createNumber(A)
        );

        await()
                .atMost(TIMEOUT)
                .until(() ->
                        agentBelieves(
                                taxi,
                                collectionState("ready")
                        )
                                && agentBelieves(taxi, position)
                );
    }

    private Literal collectionState(String state) {

        return ASSyntax.createLiteral(
                "collection_state",
                ASSyntax.createAtom(state)
        );
    }

    // Request helpers

    private TripRequest createRequest(String id) {

        return TripRequest.direct(
                new RequestId(id),
                B,
                C
        );
    }

    private Literal requestBelief(String id) {

        return ASSyntax.createLiteral(
                "request_transportation",
                ASSyntax.createString(id),
                ASSyntax.createNumber(B),
                ASSyntax.createNumber(C)
        );
    }

    private Literal completedBatch(String... ids) {

        Term[] candidates = Arrays.stream(ids)
                .map(id -> ASSyntax.createLiteral(
                        "request",
                        ASSyntax.createString(id),
                        ASSyntax.createNumber(B),
                        ASSyntax.createNumber(C)
                ))
                .toArray(Term[]::new);

        return ASSyntax.createLiteral(
                "collection_completed",
                ASSyntax.createList(candidates)
        );
    }

    private boolean hasThreeCollectedRequests(
            LocalAgArch taxi
    ) {

        // Collection order is not part of the strategy.
        // Verify that all three requests are present,
        // regardless of their ordering.

        return agentBelieves(
                taxi,
                completedBatch("request-1", "request-2", "request-3")
        ) || agentBelieves(
                taxi,
                completedBatch("request-1", "request-3", "request-2")
        ) || agentBelieves(
                taxi,
                completedBatch("request-2", "request-1", "request-3")
        ) || agentBelieves(
                taxi,
                completedBatch("request-2", "request-3", "request-1")
        ) || agentBelieves(
                taxi,
                completedBatch("request-3", "request-1", "request-2")
        ) || agentBelieves(
                taxi,
                completedBatch("request-3", "request-2", "request-1")
        );
    }
    @Test
    void shouldSelectOnlyAvailableCustomer()
            throws Exception {

        assertRevenueSelection(
                selectedCustomer("request-1"),
                List.of("request-1"),
                estimate("request-1", 12.0, 600.0)
        );
    }
    @Test
    void shouldSelectCustomerWithHighestRevenueRate()
            throws Exception {

        assertRevenueSelection(
                selectedCustomer("request-2"),

                List.of(
                        "request-1",
                        "request-2",
                        "request-3"
                ),

                estimate("request-1", 24.0, 960.0),
                estimate("request-2", 10.0, 300.0),
                estimate("request-3", 16.0, 600.0)
        );
    }
    @Test
    void shouldPreferShorterJourneyWhenRevenueRatesAreEqual()
            throws Exception {

        assertRevenueSelection(
                selectedCustomer("request-2"),

                List.of(
                        "request-1",
                        "request-2"
                ),

                estimate("request-1", 20.0, 600.0),
                estimate("request-2", 10.0, 300.0)
        );
    }
    @Test
    void shouldIgnoreEstimatesOutsideCurrentCollection()
            throws Exception {

        assertRevenueSelection(
                selectedCustomer("request-2"),

                List.of(
                        "request-1",
                        "request-2"
                ),

                estimate("request-1", 12.0, 600.0),
                estimate("request-2", 15.0, 500.0),

                // Not part of the current collection
                estimate("request-3", 100.0, 60.0)
        );
    }
    @Test
    void shouldIgnoreRequestsWithoutValidEstimates()
            throws Exception {

        assertRevenueSelection(
                selectedCustomer("request-3"),

                List.of(
                        "request-1",
                        "request-2",
                        "request-3"
                ),

                // Request 1 has no estimate

                // Request 2 has invalid service time
                estimate("request-2", 50.0, 0.0),

                // Request 3 has a valid estimate
                estimate("request-3", 15.0, 600.0)
        );
    }
    @Test
    void shouldNotSelectCustomerWhenNoValidEstimateExists()
            throws Exception {

        assertRevenueSelection(
                ASSyntax.createLiteral(
                        "no_customer_selected"
                ),

                List.of(
                        "request-1",
                        "request-2"
                ),

                estimate("request-2", 20.0, 0.0)
        );
    }
    @Test
    void shouldSelectFastestCustomerSatisfyingRemainingIncomeTarget()
            throws Exception {

        assertTargetIncomeSelection(
                100.0,
                85.0,

                selectedCustomer("request-3"),

                List.of(
                        "request-1",
                        "request-2",
                        "request-3"
                ),

                estimate("request-1", 24.0, 960.0),
                estimate("request-2", 10.0, 300.0),
                estimate("request-3", 16.0, 600.0)
        );
    }
    @Test
    void shouldMaximizeRevenueRateWhenNoCustomerSatisfiesTarget()
            throws Exception {

        assertTargetIncomeSelection(
                100.0,
                50.0,

                selectedCustomer("request-2"),

                List.of(
                        "request-1",
                        "request-2",
                        "request-3"
                ),

                estimate("request-1", 24.0, 960.0),
                estimate("request-2", 10.0, 300.0),
                estimate("request-3", 16.0, 600.0)
        );
    }
    @Test
    void shouldSelectCustomerThatExactlySatisfiesTarget()
            throws Exception {

        assertTargetIncomeSelection(
                100.0,
                90.0,

                selectedCustomer("request-2"),

                List.of(
                        "request-1",
                        "request-2"
                ),

                estimate("request-1", 9.0, 60.0),
                estimate("request-2", 10.0, 600.0)
        );
    }
    @Test
    void shouldNotSelectCustomerWhenIncomeTargetAlreadyReached()
            throws Exception {

        assertTargetIncomeSelection(
                100.0,
                100.0,

                ASSyntax.createLiteral("income_target_reached"),

                List.of(
                        "request-1",
                        "request-2"
                ),

                estimate("request-1", 24.0, 960.0),
                estimate("request-2", 10.0, 300.0)
        );
    }
    @Test
    void shouldNotSelectCustomerWhenIncomeExceedsTarget()
            throws Exception {

        assertTargetIncomeSelection(
                100.0,
                110.0,

                ASSyntax.createLiteral("income_target_reached"),

                List.of("request-1"),

                estimate("request-1", 24.0, 960.0)
        );
    }
    @Test
    void shouldNotSelectInvalidEstimateEvenWhenItSatisfiesTarget()
            throws Exception {

        assertTargetIncomeSelection(
                100.0,
                85.0,

                selectedCustomer("request-2"),

                List.of(
                        "request-1",
                        "request-2"
                ),

                estimate("request-1", 50.0, 0.0),
                estimate("request-2", 10.0, 300.0)
        );
    }
    @Test
    void shouldNotSelectCustomerWhenTargetIsUnmetAndNoValidEstimateExists()
            throws Exception {

        assertTargetIncomeSelection(
                100.0,
                85.0,

                ASSyntax.createLiteral("no_customer_selected"),

                List.of(
                        "request-1",
                        "request-2"
                ),

                estimate("request-2", 30.0, 0.0)
        );
    }
    private Literal estimate(
            String requestId,
            double fareEuros,
            double serviceTime
    ) {

        return ASSyntax.createLiteral(
                "request_estimate",
                ASSyntax.createString(requestId),
                ASSyntax.createNumber(toCents(fareEuros)),
                ASSyntax.createNumber(serviceTime)
        );
    }
    private Literal selectedCustomer(String requestId) {

        return ASSyntax.createLiteral(
                "selected_customer",
                ASSyntax.createString(requestId)
        );
    }
    private void configureSelectionStrategy(
            LocalAgArch taxi,
            String strategyName,
            List<Literal> additionalBeliefs,
            Literal... estimates
    ) {

        Literal strategy = ASSyntax.createLiteral(
                "selection_strategy",
                ASSyntax.createAtom(strategyName)
        );

        sendTestBelief(taxi, strategy);

        for (Literal belief : additionalBeliefs) {

            sendTestBelief(taxi, belief);
        }

        for (Literal estimate : estimates) {

            sendTestBelief(taxi, estimate);
        }

        await()
                .atMost(TIMEOUT)
                .until(() ->
                        agentBelieves(taxi, strategy)

                                && additionalBeliefs.stream()
                                .allMatch(belief ->
                                        agentBelieves(taxi, belief)
                                )

                                && Arrays.stream(estimates)
                                .allMatch(estimate ->
                                        agentBelieves(taxi, estimate)
                                )
                );
    }
    private void sendTestBelief(
            LocalAgArch taxi,
            Literal belief
    ) {

        taxi.receiveMsg(
                new Message(
                        "tell",
                        "test_driver",
                        "taxi",
                        belief
                )
        );
    }
    private void assertRevenueSelection(
            Literal expectedOutcome,
            List<String> requestIds,
            Literal... estimates
    ) throws Exception {

        assertSelection(
                "revenue_maximization",
                0L,
                List.of(),
                expectedOutcome,
                requestIds,
                estimates
        );
    }

    private void assertTargetIncomeSelection(
            double incomeTargetEuros,
            double earnedIncomeEuros,
            Literal expectedOutcome,
            List<String> requestIds,
            Literal... estimates
    ) throws Exception {

        List<Literal> additionalBeliefs = List.of(
                ASSyntax.createLiteral(
                        "income_target",
                        ASSyntax.createNumber(
                                toCents(incomeTargetEuros)
                        )
                )
        );

        assertSelection(
                "target_income",
                toCents(earnedIncomeEuros),
                additionalBeliefs,
                expectedOutcome,
                requestIds,
                estimates
        );
    }

    private void assertSelection(
            String strategyName,
            long initialIncomeCents,
            List<Literal> additionalBeliefs,
            Literal expectedOutcome,
            List<String> requestIds,
            Literal... estimates
    ) throws Exception {

        try (SimulationRuntime runtime =
                     createCollectionRuntime();

             var runner = createRunner(runtime)) {

            // 1. Initialize actual accumulated income

            initializeIncome(
                    runtime.taxi(),
                    initialIncomeCents
            );

            // 2. Initialize the agent

            LocalAgArch taxi = startAgent(runner, CONFIG);

            awaitReadyAgent(taxi);

            Literal initialIncomeBelief =
                    ASSyntax.parseLiteral(
                            "earned_income("
                                    + initialIncomeCents
                                    + ")[source(percept)]"
                    );

            await()
                    .atMost(TIMEOUT)
                    .until(() ->
                            agentBelieves(
                                    taxi,
                                    initialIncomeBelief
                            )
                    );

            // 3. Configure strategy and estimates

            configureSelectionStrategy(
                    taxi,
                    strategyName,
                    additionalBeliefs,
                    estimates
            );

            // 4. Submit customer requests

            for (String requestId : requestIds) {

                sendRequestBelief(taxi, requestId);
            }

            // 5. Wait for the agent to collect all requests

            await()
                    .atMost(TIMEOUT)
                    .until(() ->
                            runtime.timerService().isRunning()
                                    && agentBelieves(
                                    taxi,
                                    collectionState("collecting")
                            )
                                    && requestIds.stream()
                                    .allMatch(id ->
                                            agentBelieves(
                                                    taxi,
                                                    requestBelief(id)
                                            )
                                    )
                    );

            Literal anySelectedCustomer =
                    ASSyntax.parseLiteral(
                            "selected_customer(_)"
                    );

            assertFalse(
                    agentBelieves(taxi, anySelectedCustomer)
            );

            // 6. Complete the collection window

            runtime.clock().tick(TIMER_DEADLINE);

            // 7. Verify the decision

            await()
                    .atMost(TIMEOUT)
                    .until(() ->
                            runtime.timerService().isCompleted()
                                    && agentBelieves(
                                    taxi,
                                    expectedOutcome
                            )
                    );

            // Selection is not acceptance

            assertTrue(runtime.taxi().isAvailable());

            assertTrue(
                    runtime.taxi()
                            .getCurrentRequest()
                            .isEmpty()
            );

            // Selection must not change actual earnings

            assertEquals(
                    initialIncomeCents,
                    runtime.taxi().getEarnedIncomeCents()
            );

            // Verify absence of a selected customer when appropriate

            if (!expectedOutcome.getFunctor()
                    .equals("selected_customer")) {

                assertFalse(
                        agentBelieves(
                                taxi,
                                anySelectedCustomer
                        )
                );
            }
        }
    }
    private long toCents(double euros) {

        return Math.round(euros * 100.0);
    }
    private void initializeIncome(
            Taxi taxi,
            long earnedIncomeCents
    ) {

        if (earnedIncomeCents == 0L) {
            return;
        }

        // Complete a synthetic previous journey

        TripRequest previousRequest = TripRequest.direct(
                new RequestId("request-999"),
                A,
                B
        );

        assertTrue(taxi.acceptRequest(previousRequest));
        assertTrue(taxi.pickup());

        moveTaxiForIncomeSetup(taxi, A, B);

        assertTrue(taxi.dropOff(earnedIncomeCents));

        // Return taxi to its initial position without passenger

        moveTaxiForIncomeSetup(taxi, B, A);

        assertEquals(
                earnedIncomeCents,
                taxi.getEarnedIncomeCents()
        );

        assertEquals(A, taxi.getCurrentNode());
        assertTrue(taxi.isAvailable());
    }
    private void moveTaxiForIncomeSetup(
            Taxi taxi,
            long from,
            long to
    ) {

        double distance = 100.0;

        Route route = new Route(List.of(
                new RouteSegment(from, to, distance)
        ));

        assertTrue(taxi.startRoute(route));

        assertTrue(
                taxi.advanceMovement(distance / TAXI_SPEED)
        );
    }
    private void sendRequestBelief(
            LocalAgArch taxi,
            String requestId
    ) {

        taxi.receiveMsg(
                new Message(
                        "tell",
                        "taxi_service",
                        "taxi",
                        requestBelief(requestId)
                )
        );
    }

}