package model.network;


import java.util.*;

public class AStar {

    private final RoadNetwork roadNetwork;

    public AStar(RoadNetwork roadNetwork) {
        this.roadNetwork = roadNetwork;
    }

    public List<Long> findPath(
            long start,
            long goal
    ) {

        if (roadNetwork.getNode(start) == null
                || roadNetwork.getNode(goal) == null) {

            throw new IllegalArgumentException(
                    "Unknown start or goal node"
            );
        }

        List<Long> open = new ArrayList<>();

        Map<Long, Double> g = new HashMap<>();

        Map<Long, Long> parent = new HashMap<>();

        open.add(start);

        g.put(start, 0.0);

        while (!open.isEmpty()) {

            long current = open.stream()
                    .min(Comparator.comparingDouble(node ->
                            g.get(node)
                                    + heuristic(roadNetwork, node, goal)
                    ))
                    .orElseThrow();

            open.remove(current);

            if (current == goal) {
                return reconstructPath(parent, goal);
            }

            for (Edge edge : roadNetwork.getNeighbours(current)) {

                long neighbour = edge.destination();

                double tentativeG =
                        g.get(current) + edge.cost();

                if (!g.containsKey(neighbour)
                        || tentativeG < g.get(neighbour)) {

                    g.put(neighbour, tentativeG);

                    parent.put(neighbour, current);

                    if (!open.contains(neighbour)) {
                        open.add(neighbour);
                    }
                }
            }
        }

        return List.of();
    }

    private double heuristic(
            RoadNetwork network,
            long current,
            long goal
    ) {

        Node currentNode = network.getNode(current);
        Node goalNode = network.getNode(goal);

        return DistanceCalculator.distance(
                currentNode,
                goalNode
        );
    }

    private List<Long> reconstructPath(
            Map<Long, Long> parent,
            long goal
    ) {

        List<Long> path = new ArrayList<>();

        long current = goal;

        path.add(current);

        while (parent.containsKey(current)) {

            current = parent.get(current);

            path.add(current);
        }

        Collections.reverse(path);

        return path;
    }
}