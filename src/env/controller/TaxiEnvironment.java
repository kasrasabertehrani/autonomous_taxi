package controller;

import application.TaxiRequestService;
import jason.asSyntax.StringTerm;
import model.*;
import jason.asSyntax.Literal;
import jason.asSyntax.Structure;
import jason.environment.Environment;
import jason.environment.grid.Location;
import model.city.CityModel;
import model.request.RequestId;
import model.request.TransportationRequest;
import model.taxi.Taxi;


import java.util.Collection;
import java.util.List;
import java.util.random.RandomGenerator;

public class TaxiEnvironment extends Environment {

    private CityModel model;
    private TaxiRequestService service;
    private Taxi taxi;
    private RandomGenerator random;
    private CancellationRequestGenerator cancellationGenerator;

    private boolean demoMode = false;

    public TaxiEnvironment() {
    }

    public TaxiEnvironment(CityModel model) {
        this(model, new Taxi(0L));
    }

    public TaxiEnvironment(CityModel model, Taxi taxi) {
        this.model = model;
        this.taxi = taxi;
    }

    @Override
    public void init(String[] args) {

        LegacyTaxiBootstrap bootstrap =
                new LegacyTaxiBootstrap();

        LegacyTaxiBootstrap.Components components =
                bootstrap.create();

        this.model = components.model();

        this.taxi = components.taxi();

        this.service = components.service();

        this.random = components.random();

        this.cancellationGenerator =
                components.cancellationGenerator();

        this.demoMode = true;

        bootstrap.showView(model);
    }

    @Override
    public Collection<Literal> getPercepts(String agName) {

        if (!"taxi".equals(agName)) {
            return List.of();
        }

        return List.of(
                LocationPerceptTranslator.translateLocationForTaxi(
                        model.getTaxiLocation()
                )
        );
    }

    @Override
    public boolean executeAction(String agName, Structure action) {

        if (!"taxi".equals(agName)) {
            return false;
        }
        if (action.getFunctor().equals("early_dropoff")
                && action.getArity() == 1) {

            if (!(action.getTerm(0) instanceof StringTerm id)) {
                return false;
            }

            return taxi.earlyDropOff(
                    new RequestId(id.getString())
            );
        }
        if (action.getFunctor().equals("cancel_before_pickup")
                && action.getArity() == 1) {

            if (!(action.getTerm(0) instanceof StringTerm id)) {
                return false;
            }

            return taxi.cancelBeforePickup(new RequestId(id.getString())
            );
        }
        if (action.getFunctor().equals("dropoff")
                && action.getArity() == 0) {

            return taxi.dropOff(model.getTaxiLocation());
        }

        if (action.getFunctor().equals("pickup") && action.getArity() == 0) {

            return taxi.pickup(model.getTaxiLocation());
        }

        if (action.getFunctor().equals("move") && action.getArity() == 1) {

            Direction direction = MoveActionTranslator.toMoveCommand(action);

            boolean moved = model.moveTaxi(direction);

            if (moved) {
                attemptCancellationGeneration();
            }

            return moved;
        }

        if (action.getFunctor().equals("ready") && action.getArity() == 0) {

            return handleReadyAction();
        }

        if (action.getFunctor().equals("accept_request") && action.getArity() == 5) {

            TransportationRequest request = AcceptRequestActionTranslator.toRequest(action);

            return taxi.acceptRequest(request);
        }

        return false;
    }

    private boolean handleReadyAction() {

        if (!demoMode) {
            return true;
        }

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(2, 3),
                new Location(5, 5)
        );

        boolean result = service.processRequest(request);

        System.out.println("Request dispatched: " + result);

        return result;
    }
    private void attemptCancellationGeneration() {

        if (demoMode && random.nextDouble() > 0.8) {

            cancellationGenerator.generate().ifPresent(service::processCancellation);
        }
    }
}