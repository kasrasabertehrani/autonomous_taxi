package model.request;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RequestIdTest {

    @Test
    void shouldCreateRequestIdWhenValid() {

        RequestId requestId = new RequestId("request-1");

        assertEquals("request-1", requestId.id());
    }

    @Test
    void shouldRejectNullId() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new RequestId(null)
        );
    }

    @Test
    void shouldRejectEmptyId() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new RequestId("")
        );
    }

    @Test
    void shouldRejectIdWithInvalidPrefix() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new RequestId("invalid-id")
        );
    }
}