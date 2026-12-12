Feature: Taxi transportation

  As an autonomous taxi
  I want to accept and fulfil transportation requests
  So that I can successfully transport passengers to their destinations.

  Rule: A taxi can only serve one transportation request at a time

    Scenario: A committed taxi is not offered another transportation request
      Given a taxi with an accepted transportation request
      And another transportation request
      When the other transportation request is submitted
      Then the other transportation request should not be dispatched to the taxi
      And the taxi should retain its original transportation request
      And the taxi should remain committed to the original request without a passenger


  Rule: A taxi can only complete transportation at the requested destination

    Scenario: A taxi drops off its passenger
      Given an available taxi located at coordinates 8 and 6
      And the taxi is transporting a passenger whose destination is at coordinates 8 and 6
      When the taxi drops off the passenger
      Then the taxi should have no assigned transportation request
      And the taxi should become available

    Scenario: A taxi attempts drop-off before reaching the destination
      Given an available taxi located at coordinates 7 and 6
      And the taxi is transporting a passenger whose destination is at coordinates 8 and 6
      When the taxi attempts to drop off the passenger
      Then the drop-off should be rejected
      And the taxi should still be transporting the passenger
      And the taxi should retain its assigned transportation request

    Scenario: A taxi attempts drop-off without carrying a passenger
      Given an available taxi located at coordinates 8 and 6
      When the taxi attempts to drop off a passenger
      Then the drop-off should be rejected
      And the taxi should remain available


  Rule: A taxi autonomously fulfils transportation requests

    @integration
    Scenario: A taxi autonomously fulfils a transportation request
      Given an available taxi located at coordinates 4 and 1
      And a transportation request from coordinates 5 and 2 to 8 and 6
      When the transportation request is submitted
      Then the taxi should eventually complete the transportation request
      And the taxi should be at the requested destination
      And the taxi should become available
      And the taxi should have no assigned transportation request

    @integration
    Scenario: A taxi autonomously fulfils consecutive transportation requests
      Given an available taxi located at coordinates 4 and 1
      And a transportation request from coordinates 5 and 2 to 8 and 6
      When the transportation request is submitted
      Then the taxi should eventually complete the transportation request
      When another transportation request from coordinates 3 and 4 to 7 and 2 is submitted
      Then the taxi should eventually complete the second transportation request
      And the taxi should be at the second requested destination
      And the taxi should become available
      And the taxi should have no assigned transportation request


  Rule: A taxi maintains beliefs about its transportation commitment

    @integration
    Scenario: A taxi maintains beliefs about its transportation commitment
      Given an available taxi located at coordinates 4 and 1
      And a transportation request from coordinates 5 and 2 to 8 and 6
      When the transportation request is submitted
      Then the taxi agent should eventually believe it is going_to_pickup for the current request
      And the taxi agent should eventually believe it is transporting for the current request
      And the taxi should eventually complete the transportation request
      And the taxi agent should eventually believe it is available