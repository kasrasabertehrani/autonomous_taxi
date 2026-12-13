initialized.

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