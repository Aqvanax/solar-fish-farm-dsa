package fishpond.gui;

import fishpond.f1.FarmSchedule;
import fishpond.f1.TankSchedule;
import fishpond.f1.UrgencyGreedy;
import fishpond.f3.Alert;
import fishpond.f3.AlertBoard;
import fishpond.f3.TankMonitor;
import fishpond.sim.DiscretizedFarmDayModel;
import fishpond.sim.DiscretizedTankDayModel;
import fishpond.sim.EvnTariff;
import fishpond.sim.Farm;
import fishpond.sim.FarmDayResult;
import fishpond.sim.FarmEvaluator;
import fishpond.sim.SensorStream;
import fishpond.sim.TankDay;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.io.File;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;

/**
 * Home screen for the farmer ("Fish farm"): the 4 tanks as aquariums, sun /
 * battery / electricity price on top, an urgent alert as a red card, and the
 * day's saving. It replays the demo day: tank 2's aerator fails at 00:00 on
 * 2024-12-10. Algorithm names stay in the "Technical details" window.
 * Portrait layout (tanks 2 x 2) so it fits a phone screen and a printed page.
 */
@SuppressWarnings("serial") // Swing panels are never serialised here.
final class FarmViewPanel extends JPanel {

    static final LocalDate DEMO_DAY = LocalDate.of(2024, 12, 10);
    private static final int FAULTY_TANK = 1;
    private static final double START_OXYGEN = 6.5;
    /** Same starting charge as the F1 tab (farm) and the F3 tab (one tank). */
    private static final double START_BATTERY = 6.0;
    private static final double TANK_START_BATTERY = 2.0;
    /** No margin needed: the discrete model rounds oxygen down (experiment F1.2). Same as the F3 tab. */
    private static final double PLANNING_MARGIN = 0.0;
    private static final int MINUTES_PER_SLOT = SensorStream.MINUTES_PER_DAY / Farm.SLOTS_PER_DAY;
    private static final int MINUTES_PER_TICK = 10;
    private static final int FRAME_MS = 40;
    private static final int MIN_FONT = 12;
    private static final int MAX_FONT = 26;
    private static final Color TEXT = new Color(0x263238);
    /** Wrap width of the alert texts on a portrait screen, px. */
    private static final int TEXT_WIDTH = 430;
    private static final int ITEM_GAP = 26;

    private record TankRun(DiscretizedTankDayModel model, TankSchedule plan, SensorStream.Trace trace) {
    }

    private final Farm farm;
    private final List<TankRun> runs = new ArrayList<>();
    /** kWh in the battery at the end of each slot of the planned day. */
    private final double[] battery;
    /** Tank 1's solar share per slot; only its shape (night / weak / strong) is shown. */
    private final double[] solar;
    private final double peakSolar;
    private final TopBar top = new TopBar();
    private final List<TankView> tanks = new ArrayList<>();
    private final JLabel urgent = new JLabel(" ");
    private final JLabel mild = new JLabel(" ");
    private final JLabel saving = new JLabel();
    private final List<JComponent> texts = new ArrayList<>();
    private final Timer animation;
    private List<TankMonitor> monitors = new ArrayList<>();
    private AlertBoard alerts = new AlertBoard();
    private Timer replay;
    private int fontSize = 16;
    private int minute;

    FarmViewPanel(Farm farm, Runnable openDetails) {
        super(new BorderLayout(8, 8));
        this.farm = farm;
        int n = farm.params().tankCount();
        FarmSchedule plan = new UrgencyGreedy().plan(DiscretizedFarmDayModel.standard(
                farm.withPlanningMargin(PLANNING_MARGIN), DEMO_DAY, START_OXYGEN, START_BATTERY));
        DiscretizedFarmDayModel real = DiscretizedFarmDayModel.standard(farm, DEMO_DAY, START_OXYGEN, START_BATTERY);
        FarmEvaluator evaluator = new FarmEvaluator(farm);
        FarmDayResult planned = evaluator.evaluate(real, plan, startOxygen(n), START_BATTERY);
        boolean[][] allOn = new boolean[n][Farm.SLOTS_PER_DAY];
        for (boolean[] row : allOn) {
            Arrays.fill(row, true);
        }
        FarmDayResult alwaysOn = evaluator.evaluate(real, new FarmSchedule(allOn), startOxygen(n), START_BATTERY);
        battery = planned.batteryEndOfSlot();

        boolean[][] on = plan.on();
        for (int i = 0; i < n; i++) {
            TankDay td = farm.tankDay(DEMO_DAY, i);
            DiscretizedTankDayModel m = DiscretizedTankDayModel.standard(farm, td, START_OXYGEN, TANK_START_BATTERY);
            TankSchedule ts = new TankSchedule(on[i]);
            SensorStream.Faults f = i == FAULTY_TANK ? new SensorStream.Faults(0, -1, 0, 0, 0)
                    : SensorStream.Faults.none();
            runs.add(new TankRun(m, ts, SensorStream.generate(farm, td, ts, START_OXYGEN, f, 0.03, 1 + i)));
        }
        solar = farm.tankDay(DEMO_DAY, 0).solarKwh();
        peakSolar = Math.max(1e-9, Arrays.stream(solar).max().orElse(0));

        TankView.Sprites sprites = TankView.Sprites.load(new File("assets"));
        JPanel grid = new JPanel(new GridLayout((n + 1) / 2, 2, 14, 10));
        for (int i = 0; i < n; i++) {
            TankView v = new TankView(i + 1, farm.params().oxygenThresholdMgL(), sprites);
            tanks.add(v);
            grid.add(v);
        }

        urgent.setOpaque(true);
        urgent.setBackground(TankView.BAD);
        urgent.setForeground(Color.WHITE);
        urgent.setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));
        mild.setForeground(TEXT);
        saving.setForeground(TEXT);
        saving.setText("Saved today: " + money(alwaysOn.costVnd() - planned.costVnd())
                + " VND vs. aerators on all day");
        JButton fast = button("▶ Fast-forward 1 day", this::fastForward);
        JButton details = button("Technical details", openDetails);
        JButton smaller = button("A-", () -> setFontSize(fontSize - 2));
        JButton bigger = button("A+", () -> setFontSize(fontSize + 2));
        JPanel bottom = new JPanel(new GridLayout(0, 1, 0, 6));
        bottom.add(saving);
        bottom.add(Forms.row(fast, details));
        bottom.add(Forms.row(smaller, bigger));
        JPanel south = new JPanel(new BorderLayout(0, 6));
        south.add(urgent, BorderLayout.NORTH);
        south.add(mild, BorderLayout.CENTER);
        south.add(bottom, BorderLayout.SOUTH);
        texts.addAll(List.of(urgent, mild, saving, fast, details, smaller, bigger));

        setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        add(top, BorderLayout.NORTH);
        add(grid, BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);
        animation = new Timer(FRAME_MS, e -> tanks.forEach(t -> t.tick(FRAME_MS / 1000.0)));
        setFontSize(fontSize);
        showUntil(0);
    }

    private static double[] startOxygen(int n) {
        double[] oxygen = new double[n];
        Arrays.fill(oxygen, START_OXYGEN);
        return oxygen;
    }

    private static JButton button(String text, Runnable action) {
        JButton b = new JButton(text);
        b.setMargin(new Insets(8, 14, 8, 14));
        b.addActionListener(e -> action.run());
        return b;
    }

    /** Replays the day instantly up to {@code end} (minute of day); used for screenshots. */
    void showUntil(int end) {
        restart();
        int stop = Math.min(end, SensorStream.MINUTES_PER_DAY);
        while (minute < stop) {
            feed(minute++);
        }
        render();
    }

    /** First minute any aerator draws power, or -1; lets the screenshot show bubbles. */
    int firstMinuteAeratorRuns() {
        for (int m = 0; m < SensorStream.MINUTES_PER_DAY; m++) {
            for (TankRun r : runs) {
                if (r.trace().aeratorPowerKw()[m] > 0) {
                    return m;
                }
            }
        }
        return -1;
    }

    private void fastForward() {
        restart();
        render();
        replay = new Timer(FRAME_MS, e -> {
            int stop = Math.min(minute + MINUTES_PER_TICK, SensorStream.MINUTES_PER_DAY);
            while (minute < stop) {
                feed(minute++);
            }
            render();
            if (minute >= SensorStream.MINUTES_PER_DAY) {
                ((Timer) e.getSource()).stop();
            }
        });
        replay.start();
    }

    private void restart() {
        if (replay != null) {
            replay.stop();
        }
        minute = 0;
        alerts = new AlertBoard();
        monitors = new ArrayList<>();
        for (int i = 0; i < runs.size(); i++) {
            monitors.add(new TankMonitor(i, runs.get(i).model(), TankMonitor.Settings.defaults()));
        }
    }

    private void feed(int min) {
        for (int i = 0; i < runs.size(); i++) {
            TankRun r = runs.get(i);
            SensorStream.Trace t = r.trace();
            monitors.get(i).update(min, t.reading()[min], t.expected()[min], t.aeratorPowerKw()[min],
                    r.plan().on(min / MINUTES_PER_SLOT)).ifPresent(alerts::raise);
        }
    }

    private void render() {
        int m = Math.min(minute, SensorStream.MINUTES_PER_DAY - 1);
        for (int i = 0; i < runs.size(); i++) {
            SensorStream.Trace t = runs.get(i).trace();
            tanks.get(i).show(t.reading()[m], t.aeratorPowerKw()[m] > 0);
        }
        int slot = m / MINUTES_PER_SLOT;
        top.update(m, solar[slot] / peakSolar, battery[slot] / farm.params().batteryCapacityKwh(),
                EvnTariff.priceAt(DEMO_DAY, LocalTime.of(m / 60, m % 60)));

        List<Alert> sorted = alerts.sorted();
        Optional<Alert> first = sorted.stream().filter(Alert::urgent).findFirst();
        urgent.setVisible(first.isPresent());
        first.ifPresent(a -> urgent.setText(urgentText(a, m)));
        mild.setText(sorted.stream().filter(a -> !a.urgent()).findFirst()
                .map(a -> Forms.wrap(String.format("Note: tank %d, %s (at %s)", a.tank() + 1, headline(a),
                        hhmm(a.minute())), TEXT_WIDTH))
                .orElse(" "));
        revalidate();
    }

    /** Counts the rescue time down from when the alert was raised, so the card never shows a stale deadline. */
    private static String urgentText(Alert a, int now) {
        int left = a.rescueMinutes() - (now - a.minute());
        String deadline = left >= 0 ? String.format("go within %d min", left)
                : String.format("overdue by %d min, go now", -left);
        return Forms.wrap(String.format("⚠ TANK %d: %s, %s (raised %s)", a.tank() + 1, headline(a), deadline,
                hhmm(a.minute())), TEXT_WIDTH);
    }

    /** Farmer wording, no algorithm terms ("tier 3" is the detector that finds a broken aerator). */
    private static String headline(Alert a) {
        return switch (a.kind()) {
            case AERATOR_FAILED -> "AERATOR FAILED";
            case LOW_OXYGEN -> "OXYGEN TOO LOW";
            case SENSOR_DRIFT -> "check the oxygen sensor";
            case FAST_DROP_UNKNOWN -> "fast oxygen drop, cause unknown";
        };
    }

    private static String hhmm(int min) {
        return String.format("%02d:%02d", min / 60, min % 60);
    }

    private static String money(double vnd) {
        return String.format(Locale.ROOT, "%,.0f", vnd).replace(',', ' ');
    }

    private void setFontSize(int size) {
        fontSize = Math.max(MIN_FONT, Math.min(MAX_FONT, size));
        for (JComponent c : texts) {
            c.setFont(new Font(MainWindow.FONT, c == urgent ? Font.BOLD : Font.PLAIN,
                    c == urgent ? fontSize + 4 : fontSize));
        }
        tanks.forEach(t -> t.setFontSize(fontSize));
        top.revalidate();
        revalidate();
        repaint();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        animation.start();
    }

    @Override
    public void removeNotify() {
        animation.stop();
        if (replay != null) {
            replay.stop();
        }
        super.removeNotify();
    }

    /** Clock, sun, battery and price level, drawn so they scale with A-/A+. */
    private final class TopBar extends JComponent {
        private int shownMinute;
        private double sun;
        private double charge;
        private double price;

        void update(int min, double sunFraction, double chargeFraction, double priceVnd) {
            shownMinute = min;
            sun = sunFraction;
            charge = Math.max(0, Math.min(1, chargeFraction));
            price = priceVnd;
            repaint();
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(100, 2 * rowHeight() + 8);
        }

        private int rowHeight() {
            return fontSize + 18;
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            Font bold = new Font(MainWindow.FONT, Font.BOLD, fontSize + 4);
            Font plain = new Font(MainWindow.FONT, Font.PLAIN, fontSize + 2);
            // Row 1: clock and date. Row 2: sun, battery, price (two rows fit a phone-width screen).
            int row = rowHeight();
            text(g, String.format("%s  10 Dec 2024", hhmm(shownMinute)), bold, TEXT, 0, row / 2 + fontSize / 2);
            int cy = row + row / 2;
            int base = cy + fontSize / 2;
            int x = 0;
            int r = fontSize;
            g.setColor(sun > 0 ? new Color(0xf9a825) : new Color(0x90a4ae));
            g.fill(new Ellipse2D.Double(x, cy - r / 2.0, r, r));
            if (sun > 0) {
                for (int k = 0; k < 8; k++) {
                    double a = k * Math.PI / 4;
                    double cx = x + r / 2.0;
                    g.drawLine((int) (cx + Math.cos(a) * r * 0.7), (int) (cy + Math.sin(a) * r * 0.7),
                            (int) (cx + Math.cos(a) * r), (int) (cy + Math.sin(a) * r));
                }
            }
            String sky = sun <= 0 ? "Night" : sun < 0.35 ? "Weak sun" : "Good sun";
            x = text(g, sky, plain, TEXT, x + r + 10, base) + ITEM_GAP;

            int bw = (int) (fontSize * 2.6);
            int bh = (int) (fontSize * 1.3);
            g.setColor(charge >= 0.3 ? TankView.GOOD : TankView.WATCH);
            g.fillRect(x + 2, cy - bh / 2 + 2, (int) ((bw - 4) * charge), bh - 4);
            g.setColor(TEXT);
            g.drawRect(x, cy - bh / 2, bw, bh);
            g.fillRect(x + bw, cy - bh / 4, 4, bh / 2);
            x = text(g, String.format("Battery %.0f%%", charge * 100), plain, TEXT, x + bw + 10, base) + ITEM_GAP;

            x = text(g, "Grid price: ", plain, TEXT, x, base);
            if (price <= EvnTariff.OFF_PEAK) {
                text(g, "LOW", bold, TankView.GOOD, x, base);
            } else if (price >= EvnTariff.PEAK) {
                text(g, "PEAK", bold, TankView.BAD, x, base);
            } else {
                text(g, "NORMAL", bold, TankView.WATCH, x, base);
            }
            g.dispose();
        }

        /** Draws {@code s} and returns the x just after it. */
        private int text(Graphics2D g, String s, Font font, Color colour, int x, int baseline) {
            g.setFont(font);
            g.setColor(colour);
            g.drawString(s, x, baseline);
            FontMetrics fm = g.getFontMetrics();
            return x + fm.stringWidth(s);
        }
    }
}
