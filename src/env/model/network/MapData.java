package model.network;

import java.util.List;
import java.util.Map;

public record MapData(
        Map<Long, Node> nodes,
        List<Way> ways
) {}
