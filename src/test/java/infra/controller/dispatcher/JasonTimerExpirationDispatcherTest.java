package infra.controller.dispatcher;

import jason.asSemantics.Message;
import jason.asSyntax.ASSyntax;
import jason.infra.local.BaseLocalMAS;
import jason.infra.local.LocalAgArch;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JasonTimerExpirationDispatcherTest {

    private JasonTimerExpirationDispatcher dispatcher;

    @BeforeEach
    void setUp() {

        dispatcher = new JasonTimerExpirationDispatcher();
    }

    @Test
    void shouldRejectDispatchWhenMasRunnerIsUnavailable() {

        try (MockedStatic<BaseLocalMAS> mas =
                     mockStatic(BaseLocalMAS.class)) {

            // Arrange
            mas.when(BaseLocalMAS::getRunner)
                    .thenReturn(null);

            // Act
            boolean dispatched = dispatcher.dispatch();

            // Assert
            assertFalse(dispatched);
        }
    }

    @Test
    void shouldRejectDispatchWhenTaxiAgentDoesNotExist() {

        try (MockedStatic<BaseLocalMAS> mas =
                     mockStatic(BaseLocalMAS.class)) {

            // Arrange
            BaseLocalMAS runner = mock(BaseLocalMAS.class);

            mas.when(BaseLocalMAS::getRunner)
                    .thenReturn(runner);

            when(runner.getAg("taxi"))
                    .thenReturn(null);

            // Act
            boolean dispatched = dispatcher.dispatch();

            // Assert
            assertFalse(dispatched);
        }
    }

    @Test
    void shouldRejectDispatchWhenTaxiAgentIsNotRunning()
            throws Exception {

        try (MockedStatic<BaseLocalMAS> mas =
                     mockStatic(BaseLocalMAS.class)) {

            // Arrange
            BaseLocalMAS runner = mock(BaseLocalMAS.class);

            LocalAgArch taxi = mock(LocalAgArch.class);

            mas.when(BaseLocalMAS::getRunner)
                    .thenReturn(runner);

            when(runner.getAg("taxi"))
                    .thenReturn(taxi);

            when(taxi.isRunning())
                    .thenReturn(false);

            // Act
            boolean dispatched = dispatcher.dispatch();

            // Assert
            assertFalse(dispatched);

            verify(taxi, never())
                    .receiveMsg(any(Message.class));
        }
    }

    @Test
    void shouldDispatchExpirationMessageToTaxiAgent()
            throws Exception {

        try (MockedStatic<BaseLocalMAS> mas =
                     mockStatic(BaseLocalMAS.class)) {

            // Arrange
            BaseLocalMAS runner = mock(BaseLocalMAS.class);

            LocalAgArch taxi = mock(LocalAgArch.class);

            mas.when(BaseLocalMAS::getRunner)
                    .thenReturn(runner);

            when(runner.getAg("taxi"))
                    .thenReturn(taxi);

            when(taxi.isRunning())
                    .thenReturn(true);

            ArgumentCaptor<Message> messageCaptor =
                    ArgumentCaptor.forClass(Message.class);

            // Act
            boolean dispatched = dispatcher.dispatch();

            // Assert
            assertTrue(dispatched);

            verify(taxi).receiveMsg(messageCaptor.capture());

            Message message = messageCaptor.getValue();

            assertEquals("tell", message.getIlForce());

            assertEquals(
                    "timer_service",
                    message.getSender()
            );

            assertEquals(
                    "taxi",
                    message.getReceiver()
            );

            assertEquals(
                    ASSyntax.createLiteral("timer_expired"),
                    message.getPropCont()
            );
        }
    }
}