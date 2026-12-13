initialized.

// Travel to an adjacent node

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

// Follow a route

+!follow_route([])
    <- true.

+!follow_route([Next|Remaining])
    <-
        !travel_to_adjacent_node(Next);
        !follow_route(Remaining).