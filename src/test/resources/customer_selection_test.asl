{ include("customer_collection.asl") }

{ include("customer_selection.asl") }


// ==================================================
// Test-only plans
// ==================================================

+selection_finished[source(test_driver)]
    : collection_state(selection_ready)
    <-
        -selection_finished[source(test_driver)];

        !reset_collection.