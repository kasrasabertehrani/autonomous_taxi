package infra.utils;

import application.network.MapDataSourceProvider;
import model.network.MapData;
import model.network.Node;
import model.network.RoadDirection;
import model.network.Way;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class OsmMapDataSource implements MapDataSourceProvider {

    private final String resourcePath;

    public OsmMapDataSource(String resourcePath) {
        this.resourcePath = resourcePath;
    }

    @Override
    public MapData load() throws IOException {

        try (InputStream input = OsmMapDataSource.class.getResourceAsStream(resourcePath)) {

            if (input == null) {
                throw new IOException(
                        "Map file not found: " + resourcePath
                );
            }

            Document document = DocumentBuilderFactory
                    .newInstance()
                    .newDocumentBuilder()
                    .parse(input);

            Map<Long, Node> nodes = loadNodes(document);

            List<Way> ways = loadWays(document);

            return new MapData(nodes, ways);

        } catch (ParserConfigurationException | SAXException e) {

            throw new IOException("Unable to parse map", e);
        }
    }

    private Map<Long, Node> loadNodes(Document document) {

        Map<Long, Node> nodes = new HashMap<>();

        NodeList nodeElements = document.getElementsByTagName("node");

        for (int i = 0; i < nodeElements.getLength(); i++) {

            Element element = (Element) nodeElements.item(i);

            long id = Long.parseLong(element.getAttribute("id"));

            double latitude = Double.parseDouble(element.getAttribute("lat"));
            double longitude = Double.parseDouble(element.getAttribute("lon"));

            nodes.put(id, new Node(id, latitude, longitude));
        }

        return nodes;
    }

    private List<Way> loadWays(Document document) {

        List<Way> ways = new ArrayList<>();

        NodeList wayElements = document.getElementsByTagName("way");

        for (int i = 0; i < wayElements.getLength(); i++) {

            Element element = (Element) wayElements.item(i);

            long id = Long.parseLong(element.getAttribute("id"));

            List<Long> nodeIds = loadNodeReferences(element);

            RoadDirection direction = loadDirection(element);

            ways.add(new Way(id, nodeIds, direction));
        }

        return ways;
    }

    private List<Long> loadNodeReferences(Element way) {

        List<Long> nodeIds = new ArrayList<>();

        NodeList references = way.getElementsByTagName("nd");

        for (int i = 0; i < references.getLength(); i++) {

            Element reference = (Element) references.item(i);

            long nodeId = Long.parseLong(
                    reference.getAttribute("ref")
            );

            nodeIds.add(nodeId);
        }

        return nodeIds;
    }

    private RoadDirection loadDirection(Element way) {

        String oneway = getTagValue(way, "oneway");

        return switch (oneway) {

            case "yes", "true", "1" ->
                    RoadDirection.FORWARD;

            case "-1" ->
                    RoadDirection.BACKWARD;

            case "no", "false", "0" ->
                    RoadDirection.BIDIRECTIONAL;

            case "" -> {

                String highway = getTagValue(way, "highway");
                String junction = getTagValue(way, "junction");

                if (highway.equals("motorway")
                        || junction.equals("roundabout")) {

                    yield RoadDirection.FORWARD;
                }

                yield RoadDirection.BIDIRECTIONAL;
            }

            default -> throw new IllegalArgumentException(
                    "Unsupported oneway value: " + oneway
            );
        };
    }

    private String getTagValue(Element way, String key) {

        NodeList tags = way.getElementsByTagName("tag");

        for (int i = 0; i < tags.getLength(); i++) {

            Element tag = (Element) tags.item(i);

            if (key.equals(tag.getAttribute("k"))) {

                return tag.getAttribute("v");
            }
        }

        return "";
    }

}
