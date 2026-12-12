package controller;

import application.TaxiRequestService;
import model.*;
import model.city.CityModel;
import model.taxi.Taxi;

import javax.swing.SwingUtilities;

import java.util.Objects;
import java.util.Random;
import java.util.random.RandomGenerator;

final class LegacyTaxiBootstrap {

    public record Components(
            CityModel model,
            Taxi taxi,
            TaxiRequestService service,
            RandomGenerator random,
            CancellationRequestGenerator cancellationGenerator
    ) {}

    public Components create() {
        return create(new Random());
    }

    public Components create(RandomGenerator random) {

        Objects.requireNonNull(random);

        LocationGenerator locationGenerator =
                new RandomLocationGenerator(random, 10, 10);

        Taxi taxi = new Taxi(0L);

        CityModel model = new CityModel(
                locationGenerator.generateLocation()
        );

        TaxiRequestService service =
                new TaxiRequestService(
                        model,
                        new JasonTaxiRequestDispatcher(),
                        taxi
                );

        CancellationRequestGenerator cancellationGenerator =
                new CancellationRequestGenerator(taxi, random);

        return new Components(
                model,
                taxi,
                service,
                random,
                cancellationGenerator
        );
    }

    public void showView(CityModel model) {

        SwingUtilities.invokeLater(() -> {

            CityView view = new CityView(model);

            model.setView(view);

            view.setVisible(true);

            view.repaint();
        });
    }
}