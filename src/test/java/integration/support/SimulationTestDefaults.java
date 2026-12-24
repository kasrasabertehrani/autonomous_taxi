package integration.support;

import application.demand.DemandScheduleProvider;
import model.demand.DemandSchedule;
import model.trip.fare.FarePolicy;

import java.util.List;

public final class SimulationTestDefaults {

    public static final double DEFAULT_TIMER_DEADLINE = 15.0;

    public static final FarePolicy DEFAULT_FARE_POLICY =
            new FarePolicy(200L, 150L);

    public static final DemandScheduleProvider EMPTY_DEMAND_PROVIDER =
            () -> new DemandSchedule(List.of());

    private SimulationTestDefaults() {
    }
}