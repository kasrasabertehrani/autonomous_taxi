package application.demand;

import model.demand.DemandSchedule;

public interface DemandScheduleProvider {

    DemandSchedule load();
}