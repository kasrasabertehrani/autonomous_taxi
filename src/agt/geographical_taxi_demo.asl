{ include("geographical_taxi.asl") }

!initialize_demo.

+!initialize_demo
    <-
        .wait(position(_));
        .wait(taxi_state(available));
        submit_demo_request.