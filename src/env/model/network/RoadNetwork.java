package model.network;

import java.util.*;

public class RoadNetwork {

    private final Map<Long, Node> nodes;

    private final Map<Long, List<Edge>> adjacencyList;

    public RoadNetwork(Map<Long, Node> nodes) {

        this.nodes = Map.copyOf(nodes);

        this.adjacencyList = new HashMap<>();

        for (Long nodeId : nodes.keySet()) {
            adjacencyList.put(nodeId, new ArrayList<>());
        }
    }

    public void addEdge(long from, long to, double cost) {

        if (!nodes.containsKey(from) || !nodes.containsKey(to)) {
            throw new IllegalArgumentException(
                    "Unknown node: " + from + " -> " + to
            );
        }

        adjacencyList.get(from).add(new Edge(to, cost));
    }

    public Node getNode(long id) {
        return nodes.get(id);
    }

    public List<Edge> getNeighbours(long id) {
        return Collections.unmodifiableList(
                adjacencyList.getOrDefault(id, List.of())
        );
    }

    public int getNodeCount() {
        return nodes.size();
    }

    public int getEdgeCount() {

        return adjacencyList.values()
                .stream()
                .mapToInt(List::size)
                .sum();
    }

    public Optional<Edge> findEdge(long from, long to) {

        return adjacencyList.getOrDefault(from, List.of())
                .stream()
                .filter(edge -> edge.destination() == to)
                .min(Comparator.comparingDouble(Edge::cost));
    }
    public Collection<Node> getNodes() {

        return Collections.unmodifiableCollection(
                nodes.values()
        );
    }
}
