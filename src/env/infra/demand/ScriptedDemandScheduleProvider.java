package infra.demand;

import application.demand.DemandScheduleProvider;
import model.demand.DemandSchedule;
import model.demand.ScheduledRequest;

import java.util.List;

public final class ScriptedDemandScheduleProvider
        implements DemandScheduleProvider {

    private final DemandSchedule schedule;

    public ScriptedDemandScheduleProvider(
            List<ScheduledRequest> requests
    ) {

        this.schedule = new DemandSchedule(requests);
    }

    @Override
    public DemandSchedule load() {

        return schedule;
    }
}