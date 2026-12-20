// Temporary demonstration initialization

+!initialize_demo
    <-
        .wait(position(_));
        .wait(taxi_state(available));
        submit_demo_request.


+request_transportation(Id, Pickup, Destination)
    [source(taxi_service)]
    : taxi_state(available) & not moving(_, _)
    <-
        !serve_request(Id, Pickup, Destination).


+request_transportation(Id, Pickup, Destination)
    [source(taxi_service)]
    : not taxi_state(available) | moving(_, _)
    <-
        -request_transportation(Id, Pickup, Destination)
            [source(taxi_service)].


+!serve_request(Id, Pickup, Destination)
    : taxi_state(available) & not moving(_, _)
    <-
        accept_request(Id, Pickup, Destination);
        !navigate_to(Pickup);
        pickup;
        !navigate_to(Destination);
        dropoff;
        -request_transportation(Id, Pickup, Destination)
            [source(taxi_service)].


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