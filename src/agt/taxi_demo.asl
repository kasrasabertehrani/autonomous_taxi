// Temporary demonstration configuration.
// Replace synthetic estimates once the trip estimator is integrated.

selection_strategy(revenue_maximization).

request_estimate("request-1", 1000, 100).

{ include("taxi.asl") }