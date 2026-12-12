taxi_state(available, none).

!startup.

+!startup <-
    ready.

+position(X, Y)[source(percept)] <-
    .print("Taxi current location is: (", X, ", ", Y, ")").


+request_transportation(Id, PX, PY, DX, DY)[source(taxi_service)] <-
    !serve_request(Id, PX, PY, DX, DY).

+!serve_request(Id, PX, PY, DX, DY) <-
    accept_request(Id, PX, PY, DX, DY);

    -taxi_state(available, none);
    +taxi_state(going_to_pickup, Id);

    .print("Transportation request accepted: ", Id);

    !navigate(PX, PY);

    pickup;

    -taxi_state(going_to_pickup, Id);
    +taxi_state(transporting, Id);

    .print("Passenger picked up successfully.");

    !navigate(DX, DY);

    dropoff;

    -taxi_state(transporting, Id);
    +taxi_state(available, none);

    .print("Transportation request completed: ", Id).

@cancel_before_pickup_plan[atomic]
+cancel_transportation(Id)[source(taxi_service)]
    : taxi_state(going_to_pickup, Id)
    <-
    cancel_before_pickup(Id);

    .drop_intention(serve_request(Id, _, _, _, _));

    -taxi_state(going_to_pickup, Id);
    +taxi_state(available, none);

    -cancel_transportation(Id)[source(taxi_service)];

    .print("Transportation request cancelled before pickup: ", Id).


@cancel_during_transportation_plan[atomic]
+cancel_transportation(Id)[source(taxi_service)]
    : taxi_state(transporting, Id)
    <-
    early_dropoff(Id);

    .drop_intention(serve_request(Id, _, _, _, _));

    -taxi_state(transporting, Id);
    +taxi_state(available, none);

    -cancel_transportation(Id)[source(taxi_service)];

    .print("Transportation cancelled during journey: ", Id).

@discard_outdated_cancellation
+cancel_transportation(Id)[source(taxi_service)]
    : taxi_state(_, _)
      & not taxi_state(going_to_pickup, Id)
      & not taxi_state(transporting, Id)
    <-
    -cancel_transportation(Id)[source(taxi_service)].

// Destination reached
+!navigate(TX, TY) : position(TX, TY) <-
    .print("Destination reached.").


// Move east
+!navigate(TX, TY) : position(X, Y) & X < TX <-
    NewX = X + 1;
    move(east);
    .wait(position(NewX, Y), 2000);
    .wait(1000);
    !navigate(TX, TY).


// Move west
+!navigate(TX, TY) : position(X, Y) & X > TX <-
    NewX = X - 1;
    move(west);
    .wait(position(NewX, Y), 2000);
    .wait(1000);
    !navigate(TX, TY).


// Move south
+!navigate(TX, TY) : position(TX, Y) & Y < TY <-
    NewY = Y + 1;
    move(south);
    .wait(position(TX, NewY), 2000);
    .wait(1000);
    !navigate(TX, TY).


// Move north
+!navigate(TX, TY) : position(TX, Y) & Y > TY <-
    NewY = Y - 1;
    move(north);
    .wait(position(TX, NewY), 2000);
    .wait(1000);
    !navigate(TX, TY).