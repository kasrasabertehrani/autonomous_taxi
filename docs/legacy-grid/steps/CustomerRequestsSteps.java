package model;

import application.TaxiRequestDispatcher;
import application.TaxiRequestService;
import controller.JasonTaxiRequestDispatcher;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import jason.environment.grid.Location;
import model.network.CityModel;
import model.request.RequestId;
import model.request.TransportationRequest;
import model.taxi.Taxi;

import static org.junit.jupiter.api.Assertions.assertTrue;

public class CustomerRequestsSteps {
    private final CityModel cityModel = new CityModel(new Location(5, 5));
    private final TaxiRequestDispatcher dispatcher = new JasonTaxiRequestDispatcher();

    private TransportationRequest request;
    private TaxiRequestService service;
    private boolean result;



    @Given("a customer with pickup coordinates {int} and {int} and destination at coordinates {int} and {int}")
    public void aCustomerWithPickupCoordinatesAndAndDestinationAtCoordinatesAnd(int pickupX,
                                                                                int pickupY,
                                                                                int destinationX,
                                                                                int destinationY) {
        request = new TransportationRequest(
                        new RequestId("request-1"),
                        new Location(pickupX, pickupY),
                        new Location(destinationX, destinationY)
                        );

        service = new TaxiRequestService(cityModel, dispatcher, new Taxi(0L));

    }

    @When("the customer requests a taxi")
    public void theCustomerRequestsATaxi() {
       result = service.processRequest(request);
    }

    @Then("the taxi request should be accepted")
    public void theTaxiRequestShouldBeAccepted() {
        assertTrue(result);
    }
}
