// Initial collection state

collection_state(ready).


// Start collection upon receiving the first request

@start_collection[atomic]
+request_transportation(Id, Pickup, Destination)[source(taxi_service)]
    : collection_state(ready)
      & request_transportation(Id, Pickup, Destination)[source(taxi_service)]
    <-
        -collection_state(ready);
        +collection_state(collecting);

        start_timer.


// Additional requests are already stored as beliefs

+request_transportation(_, _, _)[source(taxi_service)]
    : collection_state(collecting).


// Complete collection when the timer expires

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


// Reset collection for the next customer

@reset_collection[atomic]
+!reset_collection
    : collection_state(selection_ready)
    <-
        .abolish(request_transportation(_, _, _)[source(taxi_service)]);
        .abolish(collection_completed(_));

        -collection_state(selection_ready);
        +collection_state(ready);

        reset_timer.


// Test-only plan: simulate completion of customer selection and journey

+selection_finished[source(test_driver)]
    : collection_state(selection_ready)
    <-
        -selection_finished[source(test_driver)];

        !reset_collection.