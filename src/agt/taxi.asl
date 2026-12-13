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

+!navigate_to(Destination)
    : position(Current) & not moving(_, _)
    <-
        infrastructure.navigation.find_path(Current, Destination, Route);
        Route = [Current | Remaining];
        !follow_route(Remaining).


+!follow_route([])
    <-
        true.


+!follow_route([Next | Remaining])
    <-
        !travel_to_adjacent_node(Next);
        !follow_route(Remaining).


+!travel_to_adjacent_node(Destination)
    : position(Destination) & not moving(_, _)
    <-
        true.


+!travel_to_adjacent_node(Destination)
    : position(Current)
      & Current \== Destination
      & not moving(_, _)
    <-
        move_to(Destination);
        .wait(position(Destination)).