package model.network;

import java.util.List;

public record Way(
        long id,
        List<Long> nodeIds,
        RoadDirection direction
) {}
