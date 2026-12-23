package fishpond.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JPanel;

/**
 * A day on one time axis (0–24 h), drawn as stacked lanes: line lanes
 * (oxygen, battery, price) and on/off lanes (one row per tank or pump).
 */
@SuppressWarnings("serial") // Swing panels are never serialised here.
final class TimelineChart extends JPanel {

    record Series(String name, double[] values, Color color) {
    }

    /** One row of the event lane: a dot at {@code minute} with its text beside it; only the text if minute < 0. */
    record Event(String row, int minute, String text, Color color) {
    }

    private sealed interface Lane permits LineLane, OnOffLane, EventLane {
        int height();
    }

    private record LineLane(String title, double min, double max, double guide, List<Series> series)
            implements Lane {
        public int height() {
            return 105;
        }
    }

    private record OnOffLane(String title, String[] rows, boolean[][] on, Color color) implements Lane {
        public int height() {
            return 22 + rows.length * 16;
        }
    }

    private record EventLane(String title, List<Event> events) implements Lane {
        public int height() {
            return 22 + events.size() * EVENT_ROW;
        }
    }

    static final Color[] PALETTE = {new Color(0x1f77b4), new Color(0xd62728), new Color(0x2ca02c),
            new Color(0x9467bd), new Color(0xff7f0e), new Color(0x8c564b)};

    private static final int LEFT = 84;
    private static final int RIGHT = 16;
    private static final int GAP = 10;
    private static final int AXIS = 24;
    private static final int EVENT_ROW = 18;
    private static final int DOT = 9;
    private static final int MINUTES_PER_DAY = 24 * 60;

    private final List<Lane> lanes = new ArrayList<>();

    TimelineChart() {
        setBackground(Color.WHITE);
    }

    void clear() {
        lanes.clear();
        refresh();
    }

    /** {@code guide} draws a dashed horizontal line (e.g. the oxygen threshold); NaN for none. */
    void addLine(String title, double min, double max, double guide, List<Series> series) {
        lanes.add(new LineLane(title, min, max, guide, List.copyOf(series)));
        refresh();
    }

    void addOnOff(String title, String[] rows, boolean[][] on, Color color) {
        lanes.add(new OnOffLane(title, rows.clone(), on, color));
        refresh();
    }

    /** Moments of the day in a lane of their own, so they never cover a curve or a label. */
    void addEvents(String title, List<Event> events) {
        lanes.add(new EventLane(title, List.copyOf(events)));
        refresh();
    }

    private void refresh() {
        int h = AXIS + GAP;
        for (Lane l : lanes) {
            h += l.height() + GAP;
        }
        setPreferredSize(new Dimension(540, h));
        revalidate();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setFont(getFont().deriveFont(Font.PLAIN, 11f));
        int width = getWidth() - LEFT - RIGHT;
        int y = GAP;
        for (Lane lane : lanes) {
            if (lane instanceof LineLane l) {
                paintLine(g, l, y, width);
            } else if (lane instanceof OnOffLane o) {
                paintOnOff(g, o, y, width);
            } else if (lane instanceof EventLane e) {
                paintEvents(g, e, y, width);
            }
            y += lane.height() + GAP;
        }
        paintAxis(g, y, width);
    }

    private void paintEvents(Graphics2D g, EventLane lane, int top, int width) {
        g.setColor(Color.DARK_GRAY);
        g.drawString(lane.title(), 6, top + 12);
        for (int i = 0; i < lane.events().size(); i++) {
            Event e = lane.events().get(i);
            int rowTop = top + 18 + i * EVENT_ROW;
            int baseline = rowTop + EVENT_ROW - 6;
            g.setColor(new Color(0xf4f6f8));
            g.fillRect(LEFT, rowTop, width, EVENT_ROW - 3);
            g.setColor(Color.DARK_GRAY);
            g.drawString(e.row(), 6, baseline);
            g.setColor(e.color());
            if (e.minute() < 0) {
                g.drawString(e.text(), LEFT + DOT, baseline);
                continue;
            }
            int x = LEFT + (int) Math.round(e.minute() * (double) width / MINUTES_PER_DAY);
            g.fillOval(x - DOT / 2, rowTop + (EVENT_ROW - 3 - DOT) / 2, DOT, DOT);
            int textWidth = g.getFontMetrics().stringWidth(e.text());
            boolean fits = x + DOT + textWidth <= LEFT + width;
            g.drawString(e.text(), fits ? x + DOT : x - DOT - textWidth, baseline);
        }
    }

    private void paintLine(Graphics2D g, LineLane l, int top, int width) {
        int h = l.height() - 18;
        int y0 = top + 16;
        g.setColor(new Color(0xf4f6f8));
        g.fillRect(LEFT, y0, width, h);
        g.setColor(Color.DARK_GRAY);
        g.drawString(l.title(), 6, top + 12);
        g.drawString(fmt(l.max()), LEFT - 44, y0 + 10);
        g.drawString(fmt(l.min()), LEFT - 44, y0 + h);
        if (!Double.isNaN(l.guide())) {
            int gy = scaleY(l.guide(), l, y0, h);
            g.setColor(Color.GRAY);
            g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1f, new float[] {4f, 4f}, 0f));
            g.drawLine(LEFT, gy, LEFT + width, gy);
            g.drawString(fmt(l.guide()), LEFT - 44, gy + 4);
        }
        g.setStroke(new BasicStroke(1.6f));
        int legendX = Math.max(LEFT + 8, 6 + g.getFontMetrics().stringWidth(l.title()) + 16);
        for (Series s : l.series()) {
            // NaN = no reading: the line breaks there instead of dropping to the axis.
            Path2D path = new Path2D.Double();
            boolean penDown = false;
            for (int i = 0; i < s.values().length; i++) {
                if (Double.isNaN(s.values()[i])) {
                    penDown = false;
                    continue;
                }
                double x = LEFT + (i + 0.5) * width / (double) s.values().length;
                double yy = scaleY(s.values()[i], l, y0, h);
                if (penDown) {
                    path.lineTo(x, yy);
                } else {
                    path.moveTo(x, yy);
                    penDown = true;
                }
            }
            g.setColor(s.color());
            g.draw(path);
            g.drawString(s.name(), legendX, top + 12);
            legendX += g.getFontMetrics().stringWidth(s.name()) + 14;
        }
    }

    private void paintOnOff(Graphics2D g, OnOffLane o, int top, int width) {
        g.setColor(Color.DARK_GRAY);
        g.drawString(o.title(), 6, top + 12);
        for (int r = 0; r < o.rows().length; r++) {
            int y = top + 18 + r * 16;
            g.setColor(new Color(0xf4f6f8));
            g.fillRect(LEFT, y, width, 12);
            g.setColor(Color.DARK_GRAY);
            g.drawString(o.rows()[r], 6, y + 10);
            boolean[] row = o.on()[r];
            g.setColor(o.color());
            for (int i = 0; i < row.length; i++) {
                if (row[i]) {
                    int x1 = LEFT + (int) Math.round(i * width / (double) row.length);
                    int x2 = LEFT + (int) Math.round((i + 1) * width / (double) row.length);
                    g.fillRect(x1, y, Math.max(1, x2 - x1), 12);
                }
            }
        }
    }

    private void paintAxis(Graphics2D g, int y, int width) {
        g.setColor(Color.DARK_GRAY);
        g.drawLine(LEFT, y, LEFT + width, y);
        for (int hour = 0; hour <= 24; hour += 3) {
            int x = LEFT + hour * width / 24;
            g.drawLine(x, y, x, y + 4);
            g.drawString(String.format("%02d:00", hour), x - 15, y + 17);
        }
    }

    private static int scaleY(double v, LineLane l, int y0, int h) {
        double f = (v - l.min()) / (l.max() - l.min());
        return y0 + h - (int) Math.round(Math.max(0, Math.min(1, f)) * h);
    }

    private static String fmt(double v) {
        return Math.abs(v) >= 100 ? String.format("%.0f", v) : String.format("%.1f", v);
    }
}
