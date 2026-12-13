initialized.

// High-level navigation

+!navigate_to(Destination)
    : position(Current) & not moving(_,_)
    <-
        navigation.find_path(Current, Destination, Route);
        Route = [Current|Remaining];
        !follow_route(Remaining).


// Recursive route following

+!follow_route([])
    <- true.

+!follow_route([Next|Remaining])
    <-
        !travel_to_adjacent_node(Next);
        !follow_route(Remaining).


// Physical movement

+!travel_to_adjacent_node(Destination)
    : position(Destination) & not moving(_,_)
    <- true.

+!travel_to_adjacent_node(Destination)
    : position(Current)
      & Current \== Destination
      & not moving(_,_)
    <-
        move_to(Destination);
        .wait(position(Destination)).