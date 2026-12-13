Feature: Customer taxi request

  As a customer
  I want to request a taxi to transport me to my destination
  So that I can reach my desired location.

  Scenario: A customer submits a valid taxi request
    Given a customer with pickup coordinates 5 and 2 and destination at coordinates 8 and 6
    When the customer requests a taxi
    Then the taxi request should be accepted

  Scenario: A customer requests a taxi from outside the city
    Given a customer with pickup coordinates 11 and 2
    And a destination at coordinates 8 and 6
    When the customer requests a taxi
    Then the taxi request should be rejected

  Scenario: A customer requests transportation outside the city
    Given a customer with pickup coordinates 5 and 2
    And a destination at coordinates 11 and 6
    When the customer requests a taxi
    Then the taxi request should be rejected

  Scenario: A customer requests transportation to their current location
    Given a customer with pickup coordinates 5 and 2
    And a destination at coordinates 5 and 2
    When the customer requests a taxi
    Then the taxi request should be rejected