Feature: Taxi movement

  A taxi can navigate through the city
  to reach its desired destination.

  Feature: Taxi movement

  Scenario Outline: A taxi moves in a specified direction
    Given a taxi located at coordinates <x> and <y>
    When the taxi moves <direction>
    Then the taxi should be located at coordinates <newX> and <newY>

    Examples:
      | x | y | direction | newX | newY |
      | 5 | 5 | east      | 6    | 5    |
      | 5 | 5 | west      | 4    | 5    |
      | 5 | 5 | north     | 5    | 4    |
      | 5 | 5 | south     | 5    | 6    |

  Scenario Outline: A taxi cannot move outside the city boundaries
    Given a taxi located at coordinates <x> and <y>
    When the taxi moves <direction>
    Then the taxi should be located at coordinates <x> and <y>
    And the movement should be rejected

    Examples:
      | x | y | direction |
      | 9 | 5 | east      |
      | 0 | 5 | west      |
      | 5 | 0 | north     |
      | 5 | 9 | south     |


  Scenario: A taxi navigates towards a target location
    Given a taxi located at coordinates 4 and 1
    When the taxi navigates towards coordinates 5 and 2
    Then the taxi should eventually be located at coordinates 5 and 2