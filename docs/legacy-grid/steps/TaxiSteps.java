package model;


import controller.JasonTestRunner;
import controller.TaxiEnvironment;
import io.cucumber.java.After;
import io.cucumber.java.en.And;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import jason.asSemantics.Message;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.environment.grid.Location;
import jason.infra.local.LocalAgArch;
import model.network.CityModel;

import java.time.Duration;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

public class TaxiSteps {

    private CityModel city;
    boolean movementResult;
    private JasonTestRunner runner;

    @Given("a taxi located at coordinates {int} and {int}")
    public void aTaxiLocatedAtCoordinatesAnd(int x, int y) {
        this.city = new CityModel(new Location(x, y));
        Location currentLocation = city.getTaxiLocation();

        assertEquals(x, currentLocation.x);
        assertEquals(y, currentLocation.y);
    }


    @When("the taxi moves {word}")
    public void theTaxiMoves(String direction) {
        Direction dir = Direction.valueOf(direction.toUpperCase());
        movementResult = city.moveTaxi(dir);
    }

    @Then("the taxi should be located at coordinates {int} and {int}")
    public void theTaxiShouldBeLocatedAtCoordinatesNewXAndNewY(int newX, int newY) {
        Location currentLocation = city.getTaxiLocation();

        assertEquals(newX, currentLocation.x);
        assertEquals(newY, currentLocation.y);

    }

    @And("the movement should be rejected")
    public void theMovementShouldBeRejected() {
        assertFalse(movementResult, "Movement should be rejected");
    }




    @Then("the taxi should eventually be located at coordinates {int} and {int}")
    public void theTaxiShouldEventuallyBeLocatedAt(int x, int y) {

        await()
                .atMost(Duration.ofSeconds(10))
                .untilAsserted(() ->
                        assertEquals(
                                new Location(x, y),
                                city.getTaxiLocation()
                        )
                );
    }

    @When("the taxi navigates towards coordinates {int} and {int}")
    public void theTaxiNavigatesTowardsCoordinatesAnd(int x, int y) throws Exception {

        TaxiEnvironment environment = new TaxiEnvironment(city);

        runner = new JasonTestRunner(environment);

        int result = runner.init(new String[]{
                "src/test/resources/navigation_test.mas2j",
                "--no-net"
        });

        assertEquals(0, result);

        runner.create();

        LocalAgArch taxi = runner.getAg("taxi");

        assertNotNull(taxi);

        runner.start();

        Literal goal = ASSyntax.createLiteral(
                "navigate",
                ASSyntax.createNumber(x),
                ASSyntax.createNumber(y)
        );

        Message message = new Message(
                "achieve",
                "test_runner",
                "taxi",
                goal
        );

        taxi.receiveMsg(message);
    }
    @After
    public void tearDown() {

        if (runner != null) {
            try {
                runner.close();
            } finally {
                runner = null;
            }
        }
    }
}
