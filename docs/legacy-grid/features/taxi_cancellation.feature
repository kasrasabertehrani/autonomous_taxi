
Feature: Taxi transportation cancellation

  As an autonomous taxi
  I want to reconsider my transportation commitments
  when a cancellation request is received
  So that I do not continue pursuing invalid intentions.

  Rule: A taxi can abandon a transportation commitment before pickup

    @integration
    Scenario: A customer cancels before pickup
      Given an available taxi located at coordinates 0 and 0
      And a transportation request from coordinates 8 and 2 to 9 and 6
      When the transportation request is submitted
      And the taxi agent receives a cancellation while going towards pickup
      Then the taxi agent should eventually believe it is available
      And the taxi should become available
      And the taxi should have no assigned transportation request
      And the taxi should not be carrying a passenger
      And the transportation request should not be recorded as completed
      And the taxi agent should no longer pursue the transportation intention


  Rule: A taxi can abandon a transportation commitment after pickup

    @integration
    Scenario: A customer cancels during transportation
      Given an available taxi located at coordinates 4 and 1
      And a transportation request from coordinates 5 and 2 to 9 and 9
      When the transportation request is submitted
      And the taxi agent receives a cancellation while transporting the passenger
      Then the taxi agent should eventually believe it is available
      And the taxi should become available
      And the taxi should have no assigned transportation request
      And the taxi should not be carrying a passenger
      And the transportation request should not be recorded as completed
      And the taxi agent should no longer pursue the transportation intention


    @integration
    Scenario: A taxi accepts another request after cancellation
      Given an available taxi located at coordinates 0 and 0
      And a transportation request from coordinates 8 and 2 to 9 and 6
      When the transportation request is submitted
      And the taxi agent receives a cancellation while going towards pickup
      Then the taxi agent should eventually believe it is available
      And the taxi should become available
      And the taxi agent should no longer pursue the transportation intention
      And the transportation request should not be recorded as completed
      When another transportation request from coordinates 3 and 4 to 7 and 2 is submitted
      Then the taxi should eventually complete the second transportation request
      And the taxi should be at the second requested destination
      And the taxi should become available
      And the taxi agent should eventually believe it is available
      And the taxi should have no assigned transportation request

    @integration
    Scenario: A taxi accepts another request after cancellation during transportation
      Given an available taxi located at coordinates 4 and 1
      And a transportation request from coordinates 5 and 2 to 9 and 9
      When the transportation request is submitted
      And the taxi agent receives a cancellation while transporting the passenger
      Then the taxi agent should eventually believe it is available
      And the taxi should become available
      And the taxi agent should no longer pursue the transportation intention
      And the taxi should not be carrying a passenger
      And the transportation request should not be recorded as completed
      When another transportation request from coordinates 3 and 4 to 7 and 2 is submitted
      Then the taxi should eventually complete the second transportation request
      And the taxi should be at the second requested destination
      And the taxi should become available
      And the taxi agent should eventually believe it is available
      And the taxi should have no assigned transportation request