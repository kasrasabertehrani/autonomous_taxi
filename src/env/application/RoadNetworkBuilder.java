package application;

import model.city.*;

public class RoadNetworkBuilder {

    public RoadNetwork build(MapData mapData) {

        RoadNetwork network =
                new RoadNetwork(mapData.nodes());

        for (Way way : mapData.ways()) {

            for (int i = 0; i < way.nodeIds().size() - 1; i++) {

                long fromId = way.nodeIds().get(i);
                long toId = way.nodeIds().get(i + 1);

                Node from = mapData.nodes().get(fromId);
                Node to = mapData.nodes().get(toId);

                if (from == null || to == null) {
                    throw new IllegalStateException(
                            "Missing node in way: " + way.id()
                    );
                }

                double cost =
                        DistanceCalculator.distance(from, to);

                switch (way.direction()) {

                    case FORWARD ->
                            network.addEdge(fromId, toId, cost);

                    case BACKWARD ->
                            network.addEdge(toId, fromId, cost);

                    case BIDIRECTIONAL -> {
                        network.addEdge(fromId, toId, cost);
                        network.addEdge(toId, fromId, cost);
                    }
                }
            }
        }

        return network;
    }
}
