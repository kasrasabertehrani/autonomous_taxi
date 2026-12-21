package application.demand;

import application.clock.SimulationClock;
import application.clock.TickListener;
import application.request.GeographicalTaxiRequestService;
import model.demand.DemandSchedule;
import model.demand.ScheduledRequest;

import java.util.List;
import java.util.Objects;

public final class DemandReplayService implements TickListener {

    private final DemandSchedule schedule;
    private final SimulationClock clock;
    private final GeographicalTaxiRequestService requestService;

    private int nextRequestIndex;

    public DemandReplayService(
            DemandSchedule schedule,
            SimulationClock clock,
            GeographicalTaxiRequestService requestService
    ) {

        this.schedule = Objects.requireNonNull(schedule);
        this.clock = Objects.requireNonNull(clock);
        this.requestService = Objects.requireNonNull(requestService);
    }

    @Override
    public void tick(double elapsedSeconds) {

        double currentTime = clock.getCurrentTime();

        List<ScheduledRequest> requests = schedule.requests();

        while (nextRequestIndex < requests.size()) {

            ScheduledRequest scheduledRequest =
                    requests.get(nextRequestIndex);

            if (scheduledRequest.releaseTimeSeconds() > currentTime) {
                return;
            }

            nextRequestIndex++;

            requestService.processRequest(
                    scheduledRequest.request()
            );
        }
    }
}