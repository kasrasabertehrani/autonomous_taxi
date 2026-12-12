package model.request;

import jason.environment.grid.Location;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

public class TransportationRequestTest {
    @Test
    void shouldThrowException_whenAnyFieldIsNull() {
        assertThrows(IllegalArgumentException.class, () -> {
            new TransportationRequest(null, new Location(5, 2), new Location(8, 6));
        });

        assertThrows(IllegalArgumentException.class, () -> {
            new TransportationRequest(new RequestId("request-1"), null, new Location(8, 6));
        });

        assertThrows(IllegalArgumentException.class, () -> {
            new TransportationRequest(new RequestId("request-1"), new Location(5, 2), null);
        });
    }
}
