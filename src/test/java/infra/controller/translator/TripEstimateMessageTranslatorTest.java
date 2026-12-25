package infra.controller.translator;

import application.estimation.TripEstimate;
import jason.asSyntax.ASSyntax;
import model.trip.RequestId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TripEstimateMessageTranslatorTest {

    @Test
    void estimateBecomesRequestEstimateWithFareAndServiceTime() throws Exception {
        TripEstimate estimate = new TripEstimate(
                new RequestId("request-1"), 650, 300.0, 5000.0, 3000.0, 2000.0);

        // the distances stay in Java: the agent only ranks by fare and service time
        assertEquals(
                ASSyntax.parseLiteral("request_estimate(\"request-1\", 650, 300)"),
                TripEstimateMessageTranslator.toLiteral(estimate));
    }
}
