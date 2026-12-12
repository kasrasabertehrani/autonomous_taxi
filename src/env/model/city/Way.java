package model.city;

import java.util.List;

public record Way(
        long id,
        List<Long> nodeIds,
        RoadDirection direction
) {}
