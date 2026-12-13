package model.request;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

class GeographicalTransportationRequestTest {

    @Test
    void shouldRejectNullRequestId() {

        assertThrows(
                NullPointerException.class,
                () -> new GeographicalTransportationRequest(
                        null,
                        1L,
                        2L
                )
        );
    }
}