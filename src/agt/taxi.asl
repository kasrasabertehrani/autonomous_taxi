{ include("customer_collection.asl") }
{ include("customer_selection.asl") }

// Transportation begins after customer selection

+selected_customer(Id)
    : collection_state(selection_ready)
      & request_transportation(Id, Pickup, Destination)
          [source(taxi_service)]
    <-
        !serve_request(Id, Pickup, Destination).

+no_customer_selected
    : collection_state(selection_ready)
    <-
        !reset_collection.

+!serve_request(Id, Pickup, Destination)
    : taxi_state(available) & not moving(_, _)
    <-
        accept_request(Id, Pickup, Destination);
        !navigate_to(Pickup);
        pickup;
        !navigate_to(Destination);
        dropoff;
        !reset_collection.


-!serve_request(Id, Pickup, Destination)
    <-
        .print("Transportation goal failed: ", Id);
        -request_transportation(Id, Pickup, Destination)
            [source(taxi_service)].


// Navigation plans

+!navigate_to(Destination)
    : position(Destination) & not moving(_, _)
    <-
        true.


+!navigate_to(Destination)
    : position(Current)
      & Current \== Destination
      & not moving(_, _)
    <-
        infra.navigation.find_path(Current, Destination, Route);
        follow_route(Route);
        .wait(position(Destination) & not moving(_, _)).