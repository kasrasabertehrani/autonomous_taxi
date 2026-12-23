package infra.controller;

import infra.bootstrap.SimulationBootstrap;
import infra.bootstrap.SimulationRuntime;

import jason.asSemantics.Message;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.asSyntax.Term;
import jason.infra.local.LocalAgArch;

import model.demand.DemandSchedule;
import model.demand.ScheduledRequest;
import model.trip.RequestId;
import model.trip.TripRequest;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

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

        try (SimulationRuntime runtime =
                     createCollectionRuntime();

             var runner = createRunner(runtime)) {

            LocalAgArch taxi = startAgent(runner, CONFIG);

            awaitReadyAgent(taxi);

            // First collection cycle
            assertTrue(
                    runtime.requestService()
                            .processRequest(
                                    createRequest("request-1")
                            )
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

            runtime.clock().tick(TIMER_DEADLINE);

            await()
                    .atMost(TIMEOUT)
                    .until(() -> agentBelieves(
                            taxi,
                            completedBatch("request-1")
                    ));

            // Simulate the completion of customer selection
            // and execution of the selected journey.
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
                    );

            // Wait without receiving requests
            runtime.clock().tick(30.0);

            assertTrue(runtime.timerService().isReady());

            // Second collection cycle
            assertTrue(
                    runtime.requestService()
                            .processRequest(
                                    createRequest("request-2")
                            )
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

            runtime.clock().tick(TIMER_DEADLINE);

            await()
                    .atMost(TIMEOUT)
                    .until(() -> agentBelieves(
                            taxi,
                            completedBatch("request-2")
                    ));

            assertTrue(runtime.timerService().isCompleted());

            assertFalse(agentBelieves(
                    taxi,
                    requestBelief("request-1")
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

        return new SimulationBootstrap().initialize(
                MAP_RESOURCE,
                A,
                TAXI_SPEED,
                TICK_INTERVAL,
                TIMER_DEADLINE,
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
}