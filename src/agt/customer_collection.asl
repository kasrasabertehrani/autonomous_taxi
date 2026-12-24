// ==================================================
// Initial collection state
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