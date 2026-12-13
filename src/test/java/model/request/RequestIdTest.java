package model.request;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class RequestIdTest {

    @Test
    void shouldCreateRequestIdWhenValid() {

        RequestId requestId = new RequestId("request-1");

        assertEquals("request-1", requestId.id());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "invalid-id",
            "123",
            " "
    })
    void shouldRejectInvalidRequestId(String id) {

        assertThrows(
                IllegalArgumentException.class,
                () -> new RequestId(id)
        );
    }
}