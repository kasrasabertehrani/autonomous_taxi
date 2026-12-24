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


+!select_for_target(_, RemainingIncome)
    : RemainingIncome <= 0
    <-
        +income_target_reached.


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


+!rank_target_candidates([], candidate(Id, _, _))
    <-
        +selected_customer(Id).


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