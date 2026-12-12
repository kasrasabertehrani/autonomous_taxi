package model.request;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

public class RequestIdTest {
    @Test
    void shouldThrowException_whenCustomerIdIsNegative() {

      assertThrows(IllegalArgumentException.class, () -> {
          RequestId.generateId(-1);
      });
    }

    @Test
    void shouldThrowException_whenCustomerIdIsNull() {
        assertThrows(IllegalArgumentException.class, () -> {
            new RequestId(null);
        });
    }

    @Test
    void shouldThrowException_whenCustomerIdIsEmpty() {
        assertThrows(IllegalArgumentException.class, () -> {
            new RequestId("");
        });
    }

    @Test
    void shouldThrowException_whenCustomerIdDoesNotStartWithCustomer() {
        assertThrows(IllegalArgumentException.class, () -> {
            new RequestId("invalid-id");
        });

    }
}
