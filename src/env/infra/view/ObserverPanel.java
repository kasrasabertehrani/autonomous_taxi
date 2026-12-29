package infra.view;

import model.network.DistanceCalculator;
import model.network.Edge;
import model.network.Node;
import model.network.RoadNetwork;
import model.taxi.Movement;
import model.taxi.Taxi;

import javax.swing.JPanel;
import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;

import infra.view.ObserverModel.Stage;

/*
 Draws the observer view. Stage changes are animated: the view moves through
 the stages one by one, so even a very short stage stays visible. This only
 affects the drawing, never the simulation.
 */
final class ObserverPanel extends JPanel {

    private static final int HEADER = 68;
    private static final int FOOTER = 66;
    private static final int LOG = 196;
    private static final int LOG_ROW = 19;
    private static final double LOG_SECONDS = 0.45;
    private static final int SIDE = 340;

    private static final double TRANSITION_SECONDS = 0.9;
    private static final double MIN_STAGE_SECONDS = 1.4;

    private static final Color TEXT = new Color(31, 42, 37);
    private static final Color MUTED = new Color(102, 115, 108);
    private static final Color HAIR = new Color(228, 231, 226);
    private static final Color LAND = new Color(238, 240, 234);
    private static final Color ACCENT = new Color(31, 122, 99);
    private static final Color SOFT = new Color(231, 242, 238);
    private static final Color DROP = new Color(176, 90, 60);
    private static final Color OTHER = new Color(138, 149, 143);
    private static final Color TAXI = new Color(244, 198, 70);

    private static final String[] STAGE_NAMES =
            {"Waiting", "Collecting requests", "To pickup", "On board", "Complete"};

    private final ObserverModel model;
    private final RoadNetwork roadNetwork;
    private final Taxi taxi;
    private final TaxiPositionProjection taxiProjection;
    private final List<Node> focus = new ArrayList<>();

    private BufferedImage baseMap;
    private boolean logOpen;
    private double logFrom;
    private long logToggledAt = System.nanoTime() - 10_000_000_000L;
    private int logBack;
    private int logSize;
    private final Map<Long, String> streetNames = loadStreetNames();
    private String baseMapKey = "";
    // Moves the overview towards a close-up of the selected request
    private AffineTransform camera = new AffineTransform();

    // View-only transition state (used on the Swing thread)
    private Stage shown = Stage.WAITING;
    private Stage previous = Stage.WAITING;
    private long changedAt = System.nanoTime();
    private double progress = 1;
    private double previousFill;
    private double currentFill;

    ObserverPanel(ObserverModel model, RoadNetwork roadNetwork, Taxi taxi) {
        this.model = model;
        this.roadNetwork = roadNetwork;
        this.taxi = taxi;
        this.taxiProjection = new TaxiPositionProjection(roadNetwork);

        Set<Long> ids = new LinkedHashSet<>();
        for (ObserverModel.Trip trip : model.allTrips()) {
            ids.addAll(trip.toPickup());
            ids.addAll(trip.toDestination());
        }
        ids.forEach(id -> focus.add(roadNetwork.getNode(id)));

        setPreferredSize(new Dimension(1200, 860));
        // Scroll back through older log lines; at the bottom it follows new ones
        addMouseWheelListener(event -> {
            if (logOpen && event.getX() < getWidth() - SIDE
                    && event.getY() >= getHeight() - FOOTER - LOG
                    && event.getY() < getHeight() - FOOTER) {
                logBack = Math.max(0, logBack - event.getWheelRotation());
                repaint();
            }
        });
        // The round Logs button opens and closes the panel
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                if (logButton().contains(event.getPoint())) {
                    toggleLogs();
                }
            }

            @Override
            public void mouseMoved(MouseEvent event) {
                setCursor(Cursor.getPredefinedCursor(logButton().contains(event.getPoint())
                        ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        setBackground(Color.WHITE);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (getWidth() <= SIDE || getHeight() <= HEADER + FOOTER + LOG) {
            return;
        }
        ObserverModel.State state = model.state();
        advance(state.stage());
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            drawMap(g, state);
            drawLog(g);
            drawLogButton(g);
            drawHeader(g, state);
            drawSide(g, state);
            drawStages(g, state);
        } finally {
            g.dispose();
        }
    }

    // Transitions

    private void advance(Stage target) {
        long now = System.nanoTime();
        double since = (now - changedAt) / 1e9;
        if (target.ordinal() > shown.ordinal() && since >= MIN_STAGE_SECONDS) {
            previous = shown;
            shown = Stage.values()[shown.ordinal() + 1];
            previousFill = currentFill;
            changedAt = now;
            since = 0;
        }
        progress = ease(since / TRANSITION_SECONDS);
    }

    /* A value that depends on the stage, blended while the stage changes. */
    private double blend(ToDoubleFunction<Stage> value) {
        double from = value.applyAsDouble(previous);
        return from + (value.applyAsDouble(shown) - from) * progress;
    }

    private double others() {
        return blend(s -> pick(s, 1, 1, 0, 0, 0));
    }

    private Point2D screen(MapProjection projection, long nodeId) {
        return camera.transform(projection.project(roadNetwork.getNode(nodeId)), null);
    }

    private AffineTransform camera(MapProjection projection, ObserverModel.Trip main,
                                   int width, int height) {
        double focus = 1 - others();
        if (main == null || focus <= 0) {
            return new AffineTransform();
        }
        List<Long> ids = new ArrayList<>(main.toPickup());
        ids.addAll(main.toDestination());
        Rectangle2D box = null;
        for (Long id : ids) {
            Point2D p = projection.project(roadNetwork.getNode(id));
            if (box == null) {
                box = new Rectangle2D.Double(p.getX(), p.getY(), 0, 0);
            } else {
                box.add(p);
            }
        }
        double zoom = Math.min(3.0, Math.min(
                (width - 200) / Math.max(1, box.getWidth()),
                (height - 200) / Math.max(1, box.getHeight())));
        zoom = Math.max(1, zoom);
        double scale = 1 + (zoom - 1) * focus;
        double centerX = width / 2.0 + (box.getCenterX() - width / 2.0) * focus;
        double centerY = height / 2.0 + (box.getCenterY() - height / 2.0) * focus;
        AffineTransform transform = new AffineTransform();
        transform.translate(width / 2.0, height / 2.0);
        transform.scale(scale, scale);
        transform.translate(-centerX, -centerY);
        return transform;
    }

    private static double ease(double x) {
        double t = Math.max(0, Math.min(1, x));
        return t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
    }

    private static double pick(Stage s, double waiting, double collecting,
                               double toPickup, double onBoard, double complete) {
        return switch (s) {
            case WAITING -> waiting;
            case COLLECTING -> collecting;
            case TO_PICKUP -> toPickup;
            case ON_BOARD -> onBoard;
            case COMPLETE -> complete;
        };
    }

    // Progress along a route

    private double meters(List<Long> nodeIds, int from) {
        double total = 0;
        for (int i = from; i + 1 < nodeIds.size(); i++) {
            total += DistanceCalculator.distance(
                    roadNetwork.getNode(nodeIds.get(i)), roadNetwork.getNode(nodeIds.get(i + 1)));
        }
        return total;
    }

    /* Part of the route already driven, between 0 and 1. */
    private double driven(List<Long> route) {
        double total = meters(route, 0);
        if (total == 0) {
            return 1;
        }
        long node = taxi.getCurrentNode();
        int index = route.indexOf(node);
        if (index < 0) {
            return 0;
        }
        double left = meters(route, index)
                - taxi.getActiveMovement().map(Movement::distanceTravelled).orElse(0.0);
        return Math.max(0, Math.min(1, 1 - left / total));
    }

    private double pickupProgress(ObserverModel.State state) {
        if (state.highlighted() == null) {
            return 0;
        }
        return state.stage().ordinal() > Stage.TO_PICKUP.ordinal()
                ? 1 : driven(state.highlighted().toPickup());
    }

    private double dropProgress(ObserverModel.State state) {
        if (state.highlighted() == null || state.stage().ordinal() < Stage.ON_BOARD.ordinal()) {
            return 0;
        }
        return state.stage() == Stage.COMPLETE ? 1 : driven(state.highlighted().toDestination());
    }

    // Map

    private void drawMap(Graphics2D parent, ObserverModel.State state) {
        int width = getWidth() - SIDE;
        int height = getHeight() - HEADER - FOOTER - logHeight();
        MapProjection projection = new MapProjection(focus, width, height, 70);

        double scale = parent.getTransform().getScaleX();
        int pixelWidth = (int) Math.ceil(width * scale);
        int pixelHeight = (int) Math.ceil(height * scale);
        camera = camera(projection, state.highlighted(), width, height);
        String key = pixelWidth + "x" + pixelHeight + camera;
        if (baseMap == null || !key.equals(baseMapKey)) {
            baseMap = renderRoads(projection, pixelWidth, pixelHeight, scale);
            baseMapKey = key;
        }

        Graphics2D g = (Graphics2D) parent.create(0, HEADER, width, height);
        try {
            g.drawImage(baseMap, 0, 0, width, height, null);
            drawRoutes(g, projection, state);
            drawTaxi(g, projection, state);
            for (ObserverModel.Trip trip : state.received()) {
                drawPins(g, projection, state, trip);
            }
            drawEffects(g, projection, state);
            g.setFont(font(Font.PLAIN, 12));
            g.setColor(MUTED);
            g.drawString("\u00a9 OpenStreetMap contributors", 80, height - 10);
        } finally {
            g.dispose();
        }
    }

    private BufferedImage renderRoads(MapProjection projection, int width, int height, double scale) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(LAND);
        g.fillRect(0, 0, width, height);
        g.scale(scale, scale);
        g.setColor(Color.WHITE);
        g.setStroke(round(6f));
        for (Node from : roadNetwork.getNodes()) {
            Point2D start = screen(projection, from.id());
            for (Edge edge : roadNetwork.getNeighbours(from.id())) {
                g.draw(new Line2D.Double(start, screen(projection, edge.destination())));
            }
        }
        g.dispose();
        return image;
    }

    private void drawRoutes(Graphics2D g, MapProjection projection, ObserverModel.State state) {
        ObserverModel.Trip main = state.highlighted();

        // Candidates draw themselves when they arrive and fade after selection
        double candidates = 0.55 * others();
        for (ObserverModel.Trip trip : state.received()) {
            if (trip != main) {
                double grown = ease((state.time() - trip.releaseTime()) / 0.9);
                stroke(g, projection, trip.toDestination(), 0, grown, OTHER, round(3f), candidates);
            }
        }
        if (main == null) {
            return;
        }

        double grown = ease((state.time() - main.releaseTime()) / 0.9);
        double destination = blend(s -> pick(s, 1, 1, 0.3, 1, 0.4));
        if (shown.ordinal() >= Stage.ON_BOARD.ordinal()) {
            double done = dropProgress(state);
            stroke(g, projection, main.toDestination(), 0, done, ACCENT, round(5f), destination * 0.3);
            stroke(g, projection, main.toDestination(), done, 1, ACCENT, round(5f), destination);
        } else {
            stroke(g, projection, main.toDestination(), 0, grown, ACCENT, round(5f), destination);
        }

        double approach = blend(s -> pick(s, 1, 1, 1, 0, 0));
        if (main.toPickup().size() > 1) {
            BasicStroke dashed = new BasicStroke(4f, BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND, 10f, new float[] {7f, 9f}, 0f);
            double from = shown == Stage.TO_PICKUP ? pickupProgress(state) : 0;
            double to = shown == Stage.TO_PICKUP ? Math.max(progress, from) : grown;
            stroke(g, projection, main.toPickup(), from, to, ACCENT, dashed, approach);
        }
    }

    /* Draws the part of a route between two fractions of its length. */
    private void stroke(Graphics2D g, MapProjection projection, List<Long> nodeIds,
                        double from, double to, Color color, BasicStroke pen, double alpha) {
        if (alpha <= 0.01 || to <= from || nodeIds.size() < 2) {
            return;
        }
        List<Point2D> points = new ArrayList<>();
        for (Long id : nodeIds) {
            points.add(screen(projection, id));
        }
        double total = 0;
        for (int i = 0; i + 1 < points.size(); i++) {
            total += points.get(i).distance(points.get(i + 1));
        }
        double start = from * total;
        double end = to * total;
        Path2D path = new Path2D.Double();
        boolean open = false;
        double travelled = 0;
        for (int i = 0; i + 1 < points.size(); i++) {
            Point2D a = points.get(i);
            Point2D b = points.get(i + 1);
            double length = a.distance(b);
            if (length > 0 && travelled + length >= start && travelled <= end) {
                Point2D p = between(a, b, (start - travelled) / length);
                Point2D q = between(a, b, (end - travelled) / length);
                if (!open) {
                    path.moveTo(p.getX(), p.getY());
                    open = true;
                }
                path.lineTo(q.getX(), q.getY());
            }
            travelled += length;
        }
        Graphics2D layer = faded(g, alpha);
        layer.setColor(color);
        layer.setStroke(pen);
        layer.draw(path);
        layer.dispose();
    }

    private static Point2D between(Point2D a, Point2D b, double fraction) {
        double t = Math.max(0, Math.min(1, fraction));
        return new Point2D.Double(a.getX() + (b.getX() - a.getX()) * t,
                a.getY() + (b.getY() - a.getY()) * t);
    }

    private void drawPins(Graphics2D g, MapProjection projection,
                          ObserverModel.State state, ObserverModel.Trip trip) {
        boolean main = trip == state.highlighted();
        Point2D pickup = screen(projection, trip.request().pickupNodeId());
        Point2D drop = screen(projection, trip.request().destinationNodeId());

        // New pins fall into place
        double arrival = ease((state.time() - trip.releaseTime()) / 0.6);
        double fall = 24 * (1 - arrival);

        double pickupAlpha = arrival * (main
                ? blend(s -> pick(s, 1, 1, 1, 0, 0))
                : others());
        double dropAlpha = arrival * (main
                ? 1
                : others());

        pin(g, pickup, 34 + fall, trip.number(), main ? ACCENT : OTHER, false, pickupAlpha);
        pin(g, drop, 20 + fall, trip.number(), main ? DROP : OTHER, true, dropAlpha);

        double age = state.time() - trip.releaseTime();
        if (age >= 0 && age < 1.4 && (main || others() > 0.5)) {
            ring(g, pickup, 8 + 34 * ease(age / 1.4), ACCENT, 0.8 * (1 - age / 1.4));
        }
    }

    private void pin(Graphics2D parent, Point2D at, double lift, int number,
                     Color color, boolean filled, double alpha) {
        if (alpha <= 0.01) {
            return;
        }
        Graphics2D g = faded(parent, alpha);
        double x = at.getX();
        double y = at.getY() - lift;
        g.setColor(color);
        g.setStroke(new BasicStroke(1.5f));
        g.draw(new Line2D.Double(at.getX(), at.getY(), x, y));
        g.fill(new Ellipse2D.Double(at.getX() - 3, at.getY() - 3, 6, 6));
        Shape head = filled
                ? new RoundRectangle2D.Double(x - 11, y - 11, 22, 22, 8, 8)
                : new Ellipse2D.Double(x - 12, y - 12, 24, 24);
        g.setColor(filled ? color : Color.WHITE);
        g.fill(head);
        g.setColor(color);
        g.setStroke(new BasicStroke(3f));
        g.draw(head);
        g.setFont(font(Font.BOLD, 12));
        g.setColor(filled ? Color.WHITE : TEXT);
        FontMetrics metrics = g.getFontMetrics();
        String label = String.valueOf(number);
        g.drawString(label, (float) (x - metrics.stringWidth(label) / 2.0), (float) (y + 4));
        g.dispose();
    }

    private void ring(Graphics2D parent, Point2D at, double radius, Color color, double alpha) {
        if (alpha <= 0.01) {
            return;
        }
        Graphics2D g = faded(parent, alpha);
        g.setColor(color);
        g.setStroke(new BasicStroke(3f));
        g.draw(new Ellipse2D.Double(at.getX() - radius, at.getY() - radius, 2 * radius, 2 * radius));
        g.dispose();
    }

    /* Boarding and drop-off rings, played during the matching transition. */
    private void drawEffects(Graphics2D g, MapProjection projection, ObserverModel.State state) {
        ObserverModel.Trip main = state.highlighted();
        if (main == null || progress >= 1) {
            return;
        }
        Long node = switch (shown) {
            case ON_BOARD -> main.request().pickupNodeId();
            case COMPLETE -> main.request().destinationNodeId();
            default -> null;
        };
        if (node != null) {
            ring(g, screen(projection, node), 10 + 50 * progress,
                    shown == Stage.COMPLETE ? DROP : ACCENT, 1 - progress);
        }
    }

    private void drawTaxi(Graphics2D g, MapProjection projection, ObserverModel.State state) {
        Point2D p = camera.transform(
                taxiProjection.project(taxi.getPositionSnapshot(), projection), null);

        // Gentle pulse while the taxi is only waiting
        double waiting = blend(s -> pick(s, 1, 0, 0, 0, 0));
        double pulse = (System.nanoTime() / 1e9) % 1.8 / 1.8;
        ring(g, p, 12 + 20 * pulse, TAXI, waiting * (1 - pulse));

        g.setColor(new Color(244, 198, 70, 70));
        g.fill(new Ellipse2D.Double(p.getX() - 18, p.getY() - 18, 36, 36));
        g.setColor(TAXI);
        g.fill(new Ellipse2D.Double(p.getX() - 10, p.getY() - 10, 20, 20));
        g.setColor(TEXT);
        g.setStroke(new BasicStroke(2f));
        g.draw(new Ellipse2D.Double(p.getX() - 10, p.getY() - 10, 20, 20));
    }

    // Header

    private void drawHeader(Graphics2D g, ObserverModel.State state) {
        g.setColor(TEXT);
        g.setFont(font(Font.BOLD, 18));
        g.drawString("Autonomous Taxi", 22, 30);
        g.setColor(MUTED);
        g.setFont(font(Font.PLAIN, 13));
        g.drawString("Observer view \u00b7 Bologna", 22, 50);
        g.drawString("Simulation time", getWidth() - 122, 54);
        g.setColor(TEXT);
        g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 26));
        g.drawString(clockText(state.time()), getWidth() - 110, 34);
        g.setColor(HAIR);
        g.drawLine(0, HEADER - 1, getWidth(), HEADER - 1);
    }

    // Log panel

    /* How far the panel is open, from 0 (closed) to 1. */
    private double logShare() {
        double t = ease((System.nanoTime() - logToggledAt) / 1e9 / LOG_SECONDS);
        return logFrom + ((logOpen ? 1 : 0) - logFrom) * t;
    }

    private int logHeight() {
        return (int) Math.round(LOG * logShare());
    }

    private void toggleLogs() {
        logFrom = logShare();
        logOpen = !logOpen;
        logToggledAt = System.nanoTime();
        javax.swing.Timer animation = new javax.swing.Timer(15, null);
        animation.addActionListener(tick -> {
            repaint();
            if ((System.nanoTime() - logToggledAt) / 1e9 > LOG_SECONDS) {
                animation.stop();
            }
        });
        animation.start();
    }

    private Ellipse2D logButton() {
        // Floats above the stage bar when closed; sits on the panel's top line when open
        return new Ellipse2D.Double(14,
                getHeight() - FOOTER - logHeight() - 66 + 40 * logShare(), 52, 52);
    }

    private void drawLogButton(Graphics2D parent) {
        Ellipse2D circle = logButton();
        double share = logShare();
        Graphics2D g = (Graphics2D) parent.create();
        g.setColor(new Color(0, 0, 0, 28));
        g.fill(new Ellipse2D.Double(circle.getX(), circle.getY() + 3, 52, 52));
        g.setColor(Color.WHITE);
        g.fill(circle);
        g.setColor(HAIR);
        g.setStroke(new BasicStroke(1f));
        g.draw(circle);
        g.setFont(font(Font.BOLD, 13));
        int x = (int) Math.round(circle.getCenterX() - g.getFontMetrics().stringWidth("Logs") / 2.0);
        int y = (int) Math.round(circle.getCenterY()) + 5;
        // "Logs" fades out and a down arrow takes its place as the panel opens
        Graphics2D label = faded(g, 1 - share);
        label.setColor(TEXT);
        label.drawString("Logs", x, y);
        label.dispose();
        Graphics2D active = faded(g, share);
        active.setColor(ACCENT);
        active.fill(circle);
        active.setColor(Color.WHITE);
        active.setStroke(round(3f));
        double cx = circle.getCenterX();
        double cy = circle.getCenterY() - 8 * (1 - share);
        Path2D arrow = new Path2D.Double();
        arrow.moveTo(cx - 9, cy - 4);
        arrow.lineTo(cx, cy + 5);
        arrow.lineTo(cx + 9, cy - 4);
        active.draw(arrow);
        active.dispose();
        g.dispose();
    }

    private void drawLog(Graphics2D parent) {
        int width = getWidth() - SIDE;
        int visible = logHeight();
        if (visible == 0) {
            return;
        }
        // Clipped to the visible part, so the panel slides up from the stage bar
        Graphics2D g = (Graphics2D) parent.create(0, getHeight() - FOOTER - visible, width, visible);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, width, LOG);
        g.setColor(HAIR);
        g.drawLine(0, 0, width, 0);

        List<EventLog.Entry> entries = EventLog.entries();
        int rows = (LOG - 40) / LOG_ROW;
        logBack = Math.min(logBack, Math.max(0, entries.size() - rows));
        // Keep the same lines on screen while the user is reading older ones
        if (logBack > 0) {
            logBack = Math.min(logBack + entries.size() - logSize, Math.max(0, entries.size() - rows));
        }
        logSize = entries.size();

        g.setColor(TEXT);
        g.setFont(font(Font.BOLD, 14));
        g.drawString("Logs", 80, 24);
        g.setColor(MUTED);
        g.setFont(font(Font.PLAIN, 12));
        String hint = logBack > 0 ? logBack + " newer below \u00b7 scroll down"
                : entries.size() + " events \u00b7 scroll for older";
        text(g, hint, width - 20, 24);

        if (entries.isEmpty()) {
            g.drawString("Nothing yet.", 20, 48);
        }
        int end = entries.size() - logBack;
        int y = 46;
        Font mono = new Font(Font.MONOSPACED, Font.PLAIN, 12);
        for (int i = Math.max(0, end - rows); i < end; i++) {
            EventLog.Entry entry = entries.get(i);
            double in = ease((System.nanoTime() - entry.addedAt()) / 1e9 / 0.5);
            Graphics2D row = faded(g, in);
            row.translate(0, 8 * (1 - in));
            if (in < 1) {
                Graphics2D flash = faded(g, 1 - in);
                flash.setColor(SOFT);
                flash.fillRect(8, y - 14, width - 16, LOG_ROW);
                flash.dispose();
            }
            row.setFont(mono);
            row.setColor(MUTED);
            row.drawString(String.format(Locale.US, "%02d:%04.1f",
                    (int) entry.time() / 60, entry.time() % 60), 20, y);
            row.setColor(kindColor(entry.kind()));
            row.setFont(font(Font.BOLD, 11));
            row.drawString(entry.kind().name().toLowerCase(Locale.ROOT), 84, y);
            row.setColor(TEXT);
            row.setFont(mono);
            String line = entry.text();
            if (row.getFontMetrics().stringWidth(line) > width - 170) {
                while (line.length() > 1
                        && row.getFontMetrics().stringWidth(line + "\u2026") > width - 170) {
                    line = line.substring(0, line.length() - 1);
                }
                line += "\u2026";
            }
            row.drawString(line, 150, y);
            row.dispose();
            y += LOG_ROW;
        }
        g.dispose();
    }

    private static Color kindColor(EventLog.Kind kind) {
        return switch (kind) {
            case MESSAGE -> ACCENT;
            case BELIEF -> MUTED;
            case ACTION -> DROP;
            case PRINT -> new Color(176, 126, 20);
        };
    }

    // Information panel

    private void drawSide(Graphics2D g, ObserverModel.State state) {
        Graphics2D base = g;
        int x = getWidth() - SIDE + 20;
        int right = getWidth() - 20;
        g.setColor(HAIR);
        g.drawLine(getWidth() - SIDE, HEADER, getWidth() - SIDE, getHeight() - FOOTER);

        // The old heading slides up and out while the new one slides in
        if (progress < 1) {
            drawStatus(g, state, previous, x, right, -14 * progress, 1 - Math.min(1, progress * 2));
        }
        drawStatus(g, state, shown, x, right,
                14 * (1 - progress), previous == shown ? 1 : Math.max(0, progress * 2 - 1));

        double slot = blend(s -> pick(s, 0, 1, 0, 0, 0));
        int y = HEADER + 88 + (int) Math.round(58 * slot);
        ObserverModel.Trip main = state.highlighted();

        // The list crossfades into one large card for the selected request
        double cardShare = others();
        if (cardShare <= 0.5 && main != null) {
            drawTripCard(g, state, main, x, right, y - 22, 1 - 2 * cardShare);
            y += 274;
        } else if (!state.received().isEmpty()) {
            g = faded(g, 2 * cardShare - 1);
            g.setColor(MUTED);
            g.setFont(font(Font.PLAIN, 12));
            g.drawString("#", x, y);
            g.drawString("Fare", x + 34, y);
            g.drawString("Time", x + 112, y);
            text(g, "\u20ac / min", right, y);
            y += 10;
            double share = others();
            for (ObserverModel.Trip trip : state.received()) {
                if (trip == main) {
                    drawRow(g, state, trip, true, x, right, y);
                    y += 54;
                } else if (share > 0.01) {
                    Graphics2D clipped = faded(g, 1);
                    clipped.clipRect(x - 8, y, SIDE - 24, (int) Math.round(54 * share));
                    drawRow(clipped, state, trip, false, x, right, y);
                    clipped.dispose();
                    y += (int) Math.round(54 * share);
                }
            }
            g.dispose();
            g = base;
        }

        y += 24;
        g.setColor(TEXT);
        g.setFont(font(Font.BOLD, 14));
        g.drawString("Recent events", x, y);
        // From pickup onward only the selected request's events remain
        double share = others();
        List<ObserverModel.Event> events = new ArrayList<>();
        for (ObserverModel.Event event : state.events()) {
            // Do not announce a step before the view has reached its stage
            boolean early = event.text().startsWith("Passenger") && shown.ordinal() < Stage.ON_BOARD.ordinal()
                    || event.text().startsWith("Dropped") && shown != Stage.COMPLETE;
            if (!early && (share > 0.01 || belongsTo(event, main))) {
                events.add(event);
            }
        }
        g.setFont(font(Font.PLAIN, 13));
        for (int i = events.size() - 1; i >= Math.max(0, events.size() - 5); i--) {
            y += 22;
            ObserverModel.Event event = events.get(i);
            double in = ease((state.time() - event.time()) / 0.6);
            Graphics2D row = faded(g, in * (belongsTo(event, main) ? 1 : share));
            row.translate(24 * (1 - in), 0);
            row.setColor(i == events.size() - 1 ? TEXT : MUTED);
            row.drawString(event.text(), x, y);
            text(row, clockText(event.time()), right, y);
            row.dispose();
        }
    }

    /* Fare, time and route of the selected request, shown large. */
    private void drawTripCard(Graphics2D parent, ObserverModel.State state, ObserverModel.Trip trip,
                              int x, int right, int y, double alpha) {
        Graphics2D g = faded(parent, alpha);
        g.translate(0, 14 * (1 - alpha));
        g.setColor(SOFT);
        g.fillRoundRect(x - 8, y, SIDE - 24, 294, 18, 18);
        g.setColor(ACCENT);
        g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(x - 8, y, SIDE - 24, 294, 18, 18);

        int left = x + 6;
        int end = right - 10;
        g.setFont(font(Font.BOLD, 14));
        g.drawString("Request " + trip.number() + " \u00b7 Selected", left, y + 26);

        g.setColor(MUTED);
        g.setFont(font(Font.PLAIN, 14));
        g.drawString("Fare", left, y + 60);
        g.drawString("Trip time", left, y + 94);
        g.setColor(TEXT);
        g.setFont(font(Font.BOLD, 24));
        text(g, ObserverModel.euros(trip.fareCents()), end, y + 62);
        text(g, duration(trip.serviceSeconds()), end, y + 96);

        g.setColor(HAIR);
        g.setStroke(new BasicStroke(1f));
        g.drawLine(left, y + 112, end, y + 112);
        g.setColor(MUTED);
        g.setFont(font(Font.PLAIN, 14));
        g.drawString("Route", left, y + 144);
        drawTimer(g, state, trip, end, y + 146);

        // The vertical bar fills from pickup to drop-off while the passenger rides
        double fill = shown == Stage.COMPLETE ? 1
                : shown == Stage.ON_BOARD ? dropProgress(state) * progress : 0;
        double top = y + 180;
        double length = 62;
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Double(left + 5, top, 6, length, 6, 6));
        g.setColor(HAIR);
        g.draw(new RoundRectangle2D.Double(left + 5, top, 6, length, 6, 6));
        g.setColor(ACCENT);
        g.fill(new RoundRectangle2D.Double(left + 5, top, 6, length * fill, 6, 6));
        g.setStroke(new BasicStroke(4f));
        g.draw(new Ellipse2D.Double(left + 2, top - 14, 12, 12));
        g.setColor(DROP);
        g.fill(new RoundRectangle2D.Double(left + 1, top + length + 1, 14, 14, 5, 5));
        if (shown == Stage.COMPLETE && progress < 1) {
            Graphics2D pulse = faded(g, 1 - progress);
            double radius = 8 + 14 * progress;
            pulse.setStroke(new BasicStroke(2f));
            pulse.draw(new Ellipse2D.Double(left + 8 - radius, top + length + 8 - radius,
                    2 * radius, 2 * radius));
            pulse.dispose();
        }

        double dot = shown == Stage.ON_BOARD ? progress
                : previous == Stage.ON_BOARD ? 1 - progress : 0;
        if (dot > 0.01) {
            Graphics2D marker = faded(g, dot);
            Ellipse2D car = new Ellipse2D.Double(left + 1, top + length * fill - 7, 14, 14);
            marker.setColor(new Color(0xF4, 0xC6, 0x46));
            marker.fill(car);
            marker.setColor(new Color(0x1F, 0x2A, 0x25));
            marker.setStroke(new BasicStroke(2f));
            marker.draw(car);
            marker.dispose();
        }

        g.setColor(TEXT);
        street(g, trip.request().pickupNodeId(), left + 26, (int) top - 2, end);
        street(g, trip.request().destinationNodeId(), left + 26, (int) (top + length) + 14, end);

        g.setColor(MUTED);
        g.setFont(font(Font.PLAIN, 13));
        long total = Math.round(meters(trip.toDestination(), 0));
        String distance = shown == Stage.ON_BOARD
                ? Math.round(total * (1 - dropProgress(state))) + " m left of " + total + " m"
                : total + " m with passenger";
        g.drawString(distance, left, y + 282);
        g.dispose();
    }

    /* Countdown beside "Route", fading in on every new stage. */
    private void drawTimer(Graphics2D parent, ObserverModel.State state, ObserverModel.Trip trip,
                           int end, int y) {
        double approach = meters(trip.toPickup(), 0);
        double paid = meters(trip.toDestination(), 0);
        double perMeter = approach + paid == 0 ? 0 : trip.serviceSeconds() / (approach + paid);
        String label;
        String value;
        if (shown == Stage.COMPLETE) {
            label = "";
            value = "Arrived";
        } else if (shown == Stage.ON_BOARD) {
            label = "to drop-off";
            value = duration(Math.ceil(paid * perMeter * (1 - dropProgress(state))));
        } else {
            label = "to pickup";
            value = duration(Math.ceil(approach * perMeter * (1 - pickupProgress(state))));
        }
        Graphics2D g = faded(parent, progress);
        g.translate(0, 8 * (1 - progress));
        g.setColor(ACCENT);
        g.setFont(font(Font.BOLD, 24));
        text(g, value, end, y);
        int width = g.getFontMetrics().stringWidth(value);
        g.setColor(MUTED);
        g.setFont(font(Font.PLAIN, 12));
        text(g, label, end - width - 8, y);
        g.dispose();
    }

    private void street(Graphics2D g, long nodeId, int x, int y, int end) {
        String name = streetNames.getOrDefault(nodeId, "Unnamed road");
        int size = 18;
        g.setFont(font(Font.BOLD, size));
        while (size > 11 && g.getFontMetrics().stringWidth(name) > end - x) {
            g.setFont(font(Font.BOLD, --size));
        }
        g.drawString(name, x, y);
    }

    /* Street names from the same map file; the road model does not keep them. */
    private static Map<Long, String> loadStreetNames() {
        Map<Long, String> names = new HashMap<>();
        try (InputStream input = ObserverPanel.class.getResourceAsStream("/filtered_map.osm")) {
            if (input == null) {
                return names;
            }
            NodeList ways = DocumentBuilderFactory.newInstance()
                    .newDocumentBuilder()
                    .parse(input)
                    .getElementsByTagName("way");
            for (int i = 0; i < ways.getLength(); i++) {
                Element way = (Element) ways.item(i);
                NodeList tags = way.getElementsByTagName("tag");
                for (int t = 0; t < tags.getLength(); t++) {
                    Element tag = (Element) tags.item(t);
                    if ("name".equals(tag.getAttribute("k"))) {
                        NodeList refs = way.getElementsByTagName("nd");
                        for (int r = 0; r < refs.getLength(); r++) {
                            names.putIfAbsent(
                                    Long.parseLong(((Element) refs.item(r)).getAttribute("ref")),
                                    tag.getAttribute("v"));
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Street names unavailable: " + e.getMessage());
        }
        return names;
    }

    private static boolean belongsTo(ObserverModel.Event event, ObserverModel.Trip main) {
        String text = event.text();
        if (text.equals("Collection started")) {
            return false;
        }
        return !text.startsWith("Request ")
                || (main != null && text.startsWith("Request " + main.number() + " "));
    }

    private void drawStatus(Graphics2D parent, ObserverModel.State state, Stage stage,
                            int x, int right, double offset, double alpha) {
        if (alpha <= 0.01) {
            return;
        }
        ObserverModel.Trip main = state.highlighted();
        int number = main == null ? 0 : main.number();
        boolean alreadyThere = main != null && main.toPickup().size() < 2;

        String title = switch (stage) {
            case WAITING -> "Waiting for requests";
            case COLLECTING -> "Collecting requests";
            case TO_PICKUP -> "Heading to pickup";
            case ON_BOARD -> "Passenger on board";
            case COMPLETE -> "Trip complete";
        };
        String detail = switch (stage) {
            case WAITING, COMPLETE -> "The taxi is free.";
            case COLLECTING -> "Request " + number + " leads on fare per minute.";
            case TO_PICKUP -> alreadyThere
                    ? "Request " + number + ": already at the pickup point."
                    : "Serving request " + number + ".";
            case ON_BOARD -> "Serving request " + number + ".";
        };

        Graphics2D g = faded(parent, alpha);
        g.translate(0, offset);
        g.setColor(TEXT);
        g.setFont(font(Font.BOLD, 20));
        g.drawString(title, x, HEADER + 34);
        g.setColor(MUTED);
        g.setFont(font(Font.PLAIN, 13));
        g.drawString(detail, x, HEADER + 56);

        String label = null;
        String value = null;
        double bar = -1;
        switch (stage) {
            case COLLECTING -> {
                label = "Time left to collect";
                value = (int) Math.ceil(state.secondsLeft()) + " s";
                bar = stageFill(state, stage);
            }
            default -> { }
        }
        if (label != null) {
            g.drawString(label, x, HEADER + 92);
            g.setColor(ACCENT);
            g.setFont(font(Font.BOLD, 20));
            text(g, value, right, HEADER + 94);
        }
        if (bar >= 0) {
            g.setColor(HAIR);
            g.fillRoundRect(x, HEADER + 104, right - x, 5, 5, 5);
            g.setColor(ACCENT);
            g.fillRoundRect(x, HEADER + 104, (int) Math.round((right - x) * bar), 5, 5, 5);
        }
        g.dispose();
    }

    private void drawRow(Graphics2D parent, ObserverModel.State state, ObserverModel.Trip trip,
                         boolean leads, int x, int right, int y) {
        double in = ease((state.time() - trip.releaseTime()) / 0.6);
        double alpha = in * (leads ? 1 : others());
        Graphics2D g = faded(parent, alpha);
        g.translate(40 * (1 - in), 0);
        if (leads) {
            g.setColor(SOFT);
            g.fillRoundRect(x - 8, y, SIDE - 24, 48, 10, 10);
        }
        g.setColor(TEXT);
        g.setFont(font(Font.BOLD, 14));
        g.drawString(String.valueOf(trip.number()), x, y + 20);
        g.setFont(font(Font.PLAIN, 14));
        g.drawString(ObserverModel.euros(trip.fareCents()), x + 34, y + 20);
        g.drawString(duration(trip.serviceSeconds()), x + 112, y + 20);
        g.setColor(leads ? ACCENT : TEXT);
        g.setFont(font(Font.BOLD, 14));
        text(g, ObserverModel.euros(trip.eurosPerMinute() * 100), right, y + 20);
        g.setFont(font(Font.PLAIN, 11));
        g.setColor(MUTED);
        g.drawString("Received " + clockText(trip.releaseTime()), x + 34, y + 39);
        g.dispose();

        if (leads) {
            // "Leading" crossfades into "Selected"
            double selected = blend(s -> pick(s, 0, 0, 1, 1, 1));
            Graphics2D tag = faded(parent, in * (1 - selected));
            tag.setFont(font(Font.PLAIN, 11));
            tag.setColor(ACCENT);
            text(tag, "Leading", right, y + 39);
            tag.dispose();
            tag = faded(parent, in * selected);
            tag.setFont(font(Font.BOLD, 11));
            tag.setColor(ACCENT);
            text(tag, "Selected", right, y + 39);
            tag.dispose();
        }
    }

    // Stages

    private double stageFill(ObserverModel.State state, Stage stage) {
        double firstArrival = model.allTrips().get(0).releaseTime();
        double fill = switch (stage) {
            case WAITING -> state.time() / firstArrival;
            case COLLECTING -> (state.time() - firstArrival)
                    / (state.time() - firstArrival + state.secondsLeft());
            case TO_PICKUP -> pickupProgress(state);
            case ON_BOARD -> dropProgress(state);
            case COMPLETE -> progress;
        };
        return Math.max(0, Math.min(1, fill));
    }

    private void drawStages(Graphics2D g, ObserverModel.State state) {
        int top = getHeight() - FOOTER;
        g.setColor(HAIR);
        g.drawLine(0, top, getWidth(), top);
        int width = (getWidth() - 40) / STAGE_NAMES.length;

        // A highlight that slides from the old stage to the new one
        double position = previous.ordinal() + (shown.ordinal() - previous.ordinal()) * progress;
        g.setColor(SOFT);
        g.fillRoundRect((int) Math.round(20 + position * width) - 8, top + 8, width + 4, 50, 14, 14);

        currentFill = stageFill(state, shown);
        for (Stage stage : Stage.values()) {
            int i = stage.ordinal();
            int x = 20 + i * width;
            double fill;
            if (stage == shown) {
                fill = currentFill;
            } else if (stage == previous) {
                fill = previousFill + (1 - previousFill) * progress;
            } else {
                fill = i < shown.ordinal() ? 1 : 0;
            }
            g.setColor(HAIR);
            g.fillRoundRect(x, top + 16, width - 12, 6, 6, 6);
            g.setColor(ACCENT);
            g.fillRoundRect(x, top + 16, (int) Math.round((width - 12) * fill), 6, 6, 6);
            g.setColor(stage == shown ? TEXT : MUTED);
            g.setFont(font(stage == shown ? Font.BOLD : Font.PLAIN, 13));
            g.drawString(STAGE_NAMES[i], x, top + 45);
        }
    }

    // Helpers

    private static Graphics2D faded(Graphics2D g, double alpha) {
        Graphics2D layer = (Graphics2D) g.create();
        // Nested layers multiply, so a faded parent stays faded
        double base = layer.getComposite() instanceof AlphaComposite composite
                ? composite.getAlpha() : 1;
        layer.setComposite(AlphaComposite.getInstance(
                AlphaComposite.SRC_OVER, (float) (base * Math.max(0, Math.min(1, alpha)))));
        return layer;
    }

    private static BasicStroke round(float width) {
        return new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    private static Font font(int style, int size) {
        return new Font(Font.SANS_SERIF, style, size);
    }

    private static void text(Graphics2D g, String value, int right, int y) {
        g.drawString(value, right - g.getFontMetrics().stringWidth(value), y);
    }

    private static String clockText(double seconds) {
        int s = (int) seconds;
        return String.format("%02d:%02d", s / 60, s % 60);
    }

    private static String duration(double seconds) {
        long s = Math.round(seconds);
        return s < 60 ? s + " s" : (s / 60) + " min " + (s % 60) + " s";
    }
}
