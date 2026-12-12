Feature: Customer generation

  Customers appear throughout the city
  requesting transportation to different destinations.

  Scenario: A new customer appears in the city
    Given a city with no customers
    When a customer is generated
    Then the city should contain 1 customer

  Scenario: A customer has a valid pickup location
    Given a city with no customers
    When a customer is generated
    Then the customer's pickup location should be within the city

  Scenario: A customer appears after a specified delay
    Given a city with no customers
    And the customer arrival delay is 3 minutes
    When the simulation reaches minute 2
    Then the city should contain 0 customer
    When the simulation reaches minute 3
    Then the city should contain 1 customer




  Scenario: Multiple customers request taxis simultaneously
    Given a city with no customers
    And the customer arrival delay is 3 minutes
    And 3 customers are expected at the next arrival
    When the simulation reaches minute 2
    Then the city should contain 0 customer
    When the simulation reaches minute 3
    Then the city should contain 3 customer