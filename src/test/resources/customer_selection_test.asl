// ==================================================
// Initial state
// ==================================================

collection_state(ready).


// ==================================================
// Customer collection
// ==================================================

@start_collection[atomic]
+request_transportation(Id, Pickup, Destination)[source(taxi_service)]
    : collection_state(ready)
      & request_transportation(Id, Pickup, Destination)[source(taxi_service)]
    <-
        -collection_state(ready);
        +collection_state(collecting);

        start_timer.


+request_transportation(_, _, _)[source(taxi_service)]
    : collection_state(collecting).


@complete_collection[atomic]
+timer_expired[source(timer_service)]
    : collection_state(collecting)
    <-
        -collection_state(collecting);
        +collection_state(selection_ready);

        -timer_expired[source(timer_service)];

        .findall(
            request(Id, Pickup, Destination),
            request_transportation(Id, Pickup, Destination)[source(taxi_service)],
            Candidates
        );

        +collection_completed(Candidates).


// ==================================================
// Candidate filtering
// ==================================================

+!find_eligible_candidates(Requests, Candidates)
    <-
        .findall(
            candidate(Id, Fare, ServiceTime),
            (
                .member(request(Id, _, _), Requests)
                & request_estimate(Id, Fare, ServiceTime)
                & .number(Fare)
                & .number(ServiceTime)
                & Fare > 0
                & ServiceTime > 0
            ),
            Candidates
        ).


// ==================================================
// Revenue maximization strategy
// ==================================================

@select_revenue_customer[atomic]
+collection_completed(Requests)
    : selection_strategy(revenue_maximization)
    <-
        !find_eligible_candidates(Requests, Candidates);

        !select_revenue_customer(Candidates).


+!select_revenue_customer([])
    <-
        +no_customer_selected.


+!select_revenue_customer([First | Remaining])
    <-
        !rank_revenue_candidates(Remaining, First).


+!rank_revenue_candidates([], candidate(Id, _, _))
    <-
        +selected_customer(Id).


+!rank_revenue_candidates(
    [candidate(Id, Fare, Time) | Remaining],
    candidate(BestId, BestFare, BestTime)
)
    <-
        Rate = Fare / Time;
        BestRate = BestFare / BestTime;

        if (
            Rate > BestRate
            | (Rate == BestRate & Time < BestTime)
        ) {
            !rank_revenue_candidates(
                Remaining,
                candidate(Id, Fare, Time)
            )
        } else {
            !rank_revenue_candidates(
                Remaining,
                candidate(BestId, BestFare, BestTime)
            )
        }.


// ==================================================
// Target income strategy
// ==================================================

@select_target_income_customer[atomic]
+collection_completed(Requests)
    : selection_strategy(target_income)
      & income_target(Target)
      & earned_income(Earned)[source(percept)]
    <-
        RemainingIncome = Target - Earned;

        !select_for_target(Requests, RemainingIncome).


// Target already achieved

+!select_for_target(_, RemainingIncome)
    : RemainingIncome <= 0
    <-
        +income_target_reached.


// Target not yet achieved

+!select_for_target(Requests, RemainingIncome)
    : RemainingIncome > 0
    <-
        !find_eligible_candidates(Requests, Candidates);

        .findall(
            candidate(Id, Fare, Time),
            (
                .member(candidate(Id, Fare, Time), Candidates)
                & Fare >= RemainingIncome
            ),
            QualifyingCandidates
        );

        !select_target_candidate(
            QualifyingCandidates,
            Candidates
        ).


// No qualifying candidate: maximize revenue rate

+!select_target_candidate([], Candidates)
    <-
        !select_revenue_customer(Candidates).


// At least one qualifying candidate: minimize service time

+!select_target_candidate([First | Remaining], _)
    <-
        !rank_target_candidates(Remaining, First).


// All qualifying candidates have been evaluated

+!rank_target_candidates([], candidate(Id, _, _))
    <-
        +selected_customer(Id).


// Compare the next qualifying candidate with the current best

+!rank_target_candidates(
    [candidate(Id, Fare, Time) | Remaining],
    candidate(BestId, BestFare, BestTime)
)
    <-
        if (Time < BestTime) {
            !rank_target_candidates(
                Remaining,
                candidate(Id, Fare, Time)
            )
        } else {
            !rank_target_candidates(
                Remaining,
                candidate(BestId, BestFare, BestTime)
            )
        }.


// ==================================================
// Collection reset
// ==================================================

@reset_collection[atomic]
+!reset_collection
    : collection_state(selection_ready)
    <-
        .abolish(request_transportation(_, _, _)[source(taxi_service)]);
        .abolish(collection_completed(_));
        .abolish(request_estimate(_, _, _));

        .abolish(selected_customer(_));
        .abolish(no_customer_selected);

        -collection_state(selection_ready);
        +collection_state(ready);

        reset_timer.


// ==================================================
// Test-only plans
// ==================================================

+selection_finished[source(test_driver)]
    : collection_state(selection_ready)
    <-
        -selection_finished[source(test_driver)];

        !reset_collection.