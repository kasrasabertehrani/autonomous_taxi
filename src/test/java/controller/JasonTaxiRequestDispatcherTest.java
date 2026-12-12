package controller;

import jason.asSemantics.Message;
import jason.asSyntax.Literal;
import jason.environment.grid.Location;
import jason.infra.local.BaseLocalMAS;
import jason.infra.local.LocalAgArch;
import model.request.RequestId;
import model.request.TransportationRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JasonTaxiRequestDispatcherTest {

    private JasonTaxiRequestDispatcher dispatcher;
    private BaseLocalMAS runner;
    private LocalAgArch taxi;
    private TransportationRequest request;

    @BeforeEach
    void setUp() {
        dispatcher = new JasonTaxiRequestDispatcher();

        runner = mock(BaseLocalMAS.class);
        taxi = mock(LocalAgArch.class);

        request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );
    }

    @Test
    void shouldDispatchRequestToRunningTaxi() {
        // Arrange
        when(runner.getAg("taxi")).thenReturn(taxi);
        when(taxi.isRunning()).thenReturn(true);

        try (MockedStatic<BaseLocalMAS> mockedMAS =
                     mockStatic(BaseLocalMAS.class)) {

            mockedMAS.when(BaseLocalMAS::getRunner)
                    .thenReturn(runner);

            // Act
            boolean result = dispatcher.dispatch(request);

            // Assert
            assertTrue(result);

            ArgumentCaptor<Message> captor =
                    ArgumentCaptor.forClass(Message.class);

            verify(taxi).receiveMsg(captor.capture());

            Message message = captor.getValue();

            assertEquals("tell", message.getIlForce());
            assertEquals("taxi_service", message.getSender());
            assertEquals("taxi", message.getReceiver());

            Literal expectedContent =
                    LocationPerceptTranslator
                            .translateLocationForCustomer(request);

            assertEquals(
                    expectedContent,
                    message.getPropCont()
            );
        }
    }

    @Test
    void shouldRejectDispatchWhenTaxiDoesNotExist() {
        // Arrange
        when(runner.getAg("taxi")).thenReturn(null);

        try (MockedStatic<BaseLocalMAS> mockedMAS =
                     mockStatic(BaseLocalMAS.class)) {

            mockedMAS.when(BaseLocalMAS::getRunner)
                    .thenReturn(runner);

            // Act
            boolean result = dispatcher.dispatch(request);

            // Assert
            assertFalse(result);
            verifyNoInteractions(taxi);
        }
    }

    @Test
    void shouldRejectDispatchWhenTaxiIsNotRunning() {
        // Arrange
        when(runner.getAg("taxi")).thenReturn(taxi);
        when(taxi.isRunning()).thenReturn(false);

        try (MockedStatic<BaseLocalMAS> mockedMAS =
                     mockStatic(BaseLocalMAS.class)) {

            mockedMAS.when(BaseLocalMAS::getRunner)
                    .thenReturn(runner);

            // Act
            boolean result = dispatcher.dispatch(request);

            // Assert
            assertFalse(result);

            verify(taxi, never())
                    .receiveMsg(any(Message.class));
        }
    }
}
