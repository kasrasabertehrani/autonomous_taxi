package controller;



import application.GeographicalTaxiRequestDispatcher;
import jason.asSemantics.Message;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.infra.local.BaseLocalMAS;
import jason.infra.local.LocalAgArch;
import model.request.GeographicalTransportationRequest;
import model.request.RequestId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GeographicalTaxiRequestDispatcherTest {

    private GeographicalTaxiRequestDispatcher dispatcher;
    private BaseLocalMAS runner;
    private LocalAgArch taxi;
    private GeographicalTransportationRequest request;

    @BeforeEach
    void setUp() {

        dispatcher = new JasonTaxiRequestDispatcher();

        runner = mock(BaseLocalMAS.class);
        taxi = mock(LocalAgArch.class);

        request = new GeographicalTransportationRequest(
                new RequestId("request-1"),
                2400707716L,
                1455212850L
        );
    }

    @Test
    void shouldDispatchGeographicalRequestToRunningTaxi() {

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

            Literal expectedContent = ASSyntax.createLiteral(
                    "request_transportation",
                    ASSyntax.createString("request-1"),
                    ASSyntax.createNumber(2400707716L),
                    ASSyntax.createNumber(1455212850L)
            );

            assertEquals(
                    expectedContent,
                    message.getPropCont()
            );
        }
    }

    @Test
    void shouldRejectDispatchWhenMASIsUnavailable() {

        // Arrange
        try (MockedStatic<BaseLocalMAS> mockedMAS =
                     mockStatic(BaseLocalMAS.class)) {

            mockedMAS.when(BaseLocalMAS::getRunner)
                    .thenReturn(null);

            // Act
            boolean result = dispatcher.dispatch(request);

            // Assert
            assertFalse(result);
            verifyNoInteractions(taxi);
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
