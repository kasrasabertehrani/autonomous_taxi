
package infra.controller.dispatcher;

import application.estimation.TripEstimate;
import application.request.GeographicalTaxiRequestDispatcher;

import jason.asSemantics.Message;
import jason.asSyntax.ASSyntax;
import jason.asSyntax.Literal;
import jason.infra.local.BaseLocalMAS;
import jason.infra.local.LocalAgArch;


import model.trip.RequestId;

import model.trip.TripRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GeographicalTaxiRequestDispatcherTest {

    private static final long PICKUP = 2400707716L;
    private static final long DESTINATION = 1455212850L;

    private static final TripEstimate ESTIMATE =
            new TripEstimate(
                    new RequestId("request-1"),
                    650L,
                    300.0,
                    5000.0,
                    3000.0,
                    2000.0
            );

    TripRequest REQUEST = new TripRequest(
            new RequestId("request-1"),
            PICKUP,
            DESTINATION,
            List.of(),
            List.of()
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

    @Test
    void shouldDispatchRequestAndItsEstimate() {

        // Arrange
        when(runner.getAg("taxi")).thenReturn(taxi);
        when(taxi.isRunning()).thenReturn(true);

        // Act
        boolean result = dispatcher.dispatch(REQUEST, ESTIMATE);

        // Assert
        assertTrue(result);

        ArgumentCaptor<Message> captor =
                ArgumentCaptor.forClass(Message.class);

        verify(taxi, times(2))
                .receiveMsg(captor.capture());

        List<Message> messages = captor.getAllValues();

        Literal expectedRequest = ASSyntax.createLiteral(
                "request_transportation",
                ASSyntax.createString("request-1"),
                ASSyntax.createNumber(PICKUP),
                ASSyntax.createNumber(DESTINATION)
        );

        Literal expectedEstimate = ASSyntax.createLiteral(
                "request_estimate",
                ASSyntax.createString("request-1"),
                ASSyntax.createNumber(650L),
                ASSyntax.createNumber(300.0)
        );

        assertEquals(
                expectedRequest,
                messages.get(0).getPropCont()
        );

        assertEquals(
                expectedEstimate,
                messages.get(1).getPropCont()
        );

        for (Message message : messages) {
            assertEquals("tell", message.getIlForce());
            assertEquals("taxi_service", message.getSender());
            assertEquals("taxi", message.getReceiver());
        }
    }

    @Test
    void shouldNotDispatchEstimateWhenRequestDispatchFails() {

        // Arrange
        when(runner.getAg("taxi")).thenReturn(taxi);
        when(taxi.isRunning()).thenReturn(false);

        // Act
        boolean result = dispatcher.dispatch(REQUEST, ESTIMATE);

        // Assert
        assertFalse(result);

        verify(taxi, times(1)).isRunning();

        verify(taxi, never())
                .receiveMsg(any(Message.class));
    }

    @Test
    void shouldReportFailureWhenEstimateDispatchFails() {

        // Arrange
        when(runner.getAg("taxi")).thenReturn(taxi);

        when(taxi.isRunning())
                .thenReturn(true, false);

        // Act
        boolean result = dispatcher.dispatch(REQUEST, ESTIMATE);

        // Assert
        assertFalse(result);

        verify(taxi, times(2)).isRunning();

        verify(taxi, times(1))
                .receiveMsg(any(Message.class));
    }
}
