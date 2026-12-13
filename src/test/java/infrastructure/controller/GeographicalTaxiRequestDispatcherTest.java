
package infrastructure.controller;

import application.GeographicalTaxiRequestDispatcher;

import infrastructure.controller.JasonTaxiRequestDispatcher;
import jason.asSemantics.Message;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.infra.local.BaseLocalMAS;
import jason.infra.local.LocalAgArch;

import model.request.GeographicalTransportationRequest;
import model.request.RequestId;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GeographicalTaxiRequestDispatcherTest {

    private static final long PICKUP = 2400707716L;
    private static final long DESTINATION = 1455212850L;

    private static final GeographicalTransportationRequest REQUEST =
            new GeographicalTransportationRequest(
                    new RequestId("request-1"),
                    PICKUP,
                    DESTINATION
            );

    private GeographicalTaxiRequestDispatcher dispatcher;
    private BaseLocalMAS runner;
    private LocalAgArch taxi;

    private MockedStatic<BaseLocalMAS> mockedMAS;

    @BeforeEach
    void setUp() {

        dispatcher = new JasonTaxiRequestDispatcher();

        runner = mock(BaseLocalMAS.class);
        taxi = mock(LocalAgArch.class);

        mockedMAS = mockStatic(BaseLocalMAS.class);

        mockedMAS.when(BaseLocalMAS::getRunner)
                .thenReturn(runner);
    }

    @AfterEach
    void tearDown() {

        if (mockedMAS != null) {
            mockedMAS.close();
        }
    }

    @Test
    void shouldDispatchGeographicalRequestToRunningTaxi() {

        // Arrange
        when(runner.getAg("taxi")).thenReturn(taxi);
        when(taxi.isRunning()).thenReturn(true);

        // Act
        boolean result = dispatcher.dispatch(REQUEST);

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
                ASSyntax.createNumber(PICKUP),
                ASSyntax.createNumber(DESTINATION)
        );

        assertEquals(
                expectedContent,
                message.getPropCont()
        );
    }

    @Test
    void shouldRejectDispatchWhenMASIsUnavailable() {

        // Arrange
        mockedMAS.when(BaseLocalMAS::getRunner)
                .thenReturn(null);

        // Act
        boolean result = dispatcher.dispatch(REQUEST);

        // Assert
        assertFalse(result);

        verifyNoInteractions(runner, taxi);
    }

    @Test
    void shouldRejectDispatchWhenTaxiDoesNotExist() {

        // Arrange
        when(runner.getAg("taxi")).thenReturn(null);

        // Act
        boolean result = dispatcher.dispatch(REQUEST);

        // Assert
        assertFalse(result);

        verify(runner).getAg("taxi");
        verifyNoInteractions(taxi);
    }

    @Test
    void shouldRejectDispatchWhenTaxiIsNotRunning() {

        // Arrange
        when(runner.getAg("taxi")).thenReturn(taxi);
        when(taxi.isRunning()).thenReturn(false);

        // Act
        boolean result = dispatcher.dispatch(REQUEST);

        // Assert
        assertFalse(result);

        verify(taxi).isRunning();

        verify(taxi, never())
                .receiveMsg(any(Message.class));
    }
}
