package controller;

import jason.environment.grid.Location;
import model.request.CancellationRequest;
import model.request.RequestId;
import model.request.TransportationRequest;
import model.taxi.Taxi;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.random.RandomGenerator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

public class CancellationRequestGeneratorTest {
    @Test
    void shouldNotGenerateCancellationWhenNoRequestIsAssigned() {
        // Arrange
        Taxi taxi = new Taxi(0L);
        RandomGenerator random = mock(RandomGenerator.class);

        CancellationRequestGenerator generator =
                new CancellationRequestGenerator(taxi, random);

        // Act
        Optional<CancellationRequest> result = generator.generate();

        // Assert
        assertTrue(result.isEmpty());
        verifyNoInteractions(random);
    }
    @Test
    void shouldGenerateCancellationWhenRandomConditionIsSatisfied() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        taxi.acceptRequest(request);

        RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextDouble()).thenReturn(0.8);

        CancellationRequestGenerator generator =
                new CancellationRequestGenerator(taxi, random);

        // Act
        Optional<CancellationRequest> result = generator.generate();

        // Assert
        assertEquals(
                Optional.of(new CancellationRequest(request.requestId())),
                result
        );
    }
    @Test
    void shouldNotGenerateCancellationWhenRandomConditionIsNotSatisfied() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        taxi.acceptRequest(request);

        RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextDouble()).thenReturn(0.5);

        CancellationRequestGenerator generator =
                new CancellationRequestGenerator(taxi, random);

        // Act
        Optional<CancellationRequest> result = generator.generate();

        // Assert
        assertTrue(result.isEmpty());
    }
    @Test
    void shouldNotGenerateCancellationTwiceForTheSameRequest() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        taxi.acceptRequest(request);

        RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextDouble()).thenReturn(0.9);

        CancellationRequestGenerator generator =
                new CancellationRequestGenerator(taxi, random);

        // Act
        Optional<CancellationRequest> first = generator.generate();
        Optional<CancellationRequest> second = generator.generate();

        // Assert
        assertTrue(first.isPresent());
        assertTrue(second.isEmpty());

        verify(random, times(1)).nextDouble();
    }
    @Test
    void shouldNotReevaluateRequestAfterNegativeCancellationDecision() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest request = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        taxi.acceptRequest(request);

        RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextDouble()).thenReturn(0.4, 0.9);

        CancellationRequestGenerator generator =
                new CancellationRequestGenerator(taxi, random);

        // Act
        Optional<CancellationRequest> first = generator.generate();
        Optional<CancellationRequest> second = generator.generate();

        // Assert
        assertTrue(first.isEmpty());
        assertTrue(second.isEmpty());

        verify(random, times(1)).nextDouble();
    }
    @Test
    void shouldEvaluateNewTransportationRequest() {
        // Arrange
        Taxi taxi = new Taxi(0L);

        TransportationRequest firstRequest = new TransportationRequest(
                new RequestId("request-1"),
                new Location(5, 2),
                new Location(8, 6)
        );

        TransportationRequest secondRequest = new TransportationRequest(
                new RequestId("request-2"),
                new Location(3, 4),
                new Location(7, 2)
        );

        RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextDouble()).thenReturn(0.4, 0.9);

        CancellationRequestGenerator generator =
                new CancellationRequestGenerator(taxi, random);

        // Act
        assertTrue(taxi.acceptRequest(firstRequest));

        Optional<CancellationRequest> first = generator.generate();

        assertTrue(taxi.pickup(firstRequest.pickup()));
        assertTrue(taxi.dropOff(firstRequest.destination()));

        assertTrue(taxi.acceptRequest(secondRequest));

        Optional<CancellationRequest> second = generator.generate();

        // Assert
        assertTrue(first.isEmpty());

        assertEquals(
                Optional.of(
                        new CancellationRequest(secondRequest.requestId())
                ),
                second
        );

        verify(random, times(2)).nextDouble();
    }
}
