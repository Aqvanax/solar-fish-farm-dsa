package fishpond.gui;

import fishpond.sim.Farm;
import fishpond.sim.WeatherYear;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.JTabbedPane;
import javax.swing.UIManager;
import javax.swing.plaf.FontUIResource;

/** The farm screen, and the three technical tabs: F1 scheduling, F2 pumps, F3 alarms. */
public final class MainWindow {

    static final String FONT = "DejaVu Sans";

    private MainWindow() {
    }

    /** DejaVu Sans has the symbols the screens use (✔ ⚠ ✖ ▶); the JDK default font misses some. */
    static void useVietnameseFont() {
        boolean present = Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getAvailableFontFamilyNames()).contains(FONT);
        if (!present) {
            return;
        }
        for (Object key : Collections.list(UIManager.getDefaults().keys())) {
            if (UIManager.get(key) instanceof FontUIResource f) {
                UIManager.put(key, new FontUIResource(FONT, f.getStyle(), 12));
            }
        }
    }

    public static JTabbedPane tabs(Farm farm, WeatherYear weather) {
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("F1 Aerators", new SchedulePanel(farm));
        tabs.addTab("F2 Pump jobs", new PumpPanel(weather));
        tabs.addTab("F3 Alarms", new AlarmPanel(farm));
        return tabs;
    }

    public static void open(Farm farm, WeatherYear weather) {
        useVietnameseFont();
        JFrame frame = new JFrame("Solar fish farm");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setContentPane(new FarmViewPanel(farm, () -> openDetails(farm, weather)));
        frame.setSize(Forms.PORTRAIT);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    private static JFrame details;

    /** The three technical tabs, in their own window so the farm screen stays visible. */
    private static void openDetails(Farm farm, WeatherYear weather) {
        if (details == null) {
            details = new JFrame("Technical details");
            details.setContentPane(tabs(farm, weather));
            details.setSize(Forms.PORTRAIT);
            details.setLocationByPlatform(true);
        }
        details.setVisible(true);
        details.toFront();
    }

    /**
     * Renders each tab after pressing its main button, without a window, to
     * PNG files: {@code java -Djava.awt.headless=true -cp bin fishpond.gui.MainWindow out/}.
     * Used to check the layout and to put screenshots into the report.
     */
    public static void main(String[] args) throws IOException {
        File dir = new File(args.length > 0 ? args[0] : "results/screens");
        dir.mkdirs();
        useVietnameseFont();
        Farm farm = Farm.loadDefault();
        WeatherYear weather = WeatherYear.load(WeatherYear.DEFAULT_FILE);
        FarmViewPanel view = new FarmViewPanel(farm, () -> { });
        save(view, new File(dir, "farm_view_0000.png"));
        view.showUntil(6 * 60);
        save(view, new File(dir, "farm_view_0600.png"));
        int aerating = view.firstMinuteAeratorRuns();
        if (aerating >= 0) {
            view.showUntil(aerating + 1);
            save(view, new File(dir, "farm_view_aerating.png"));
            System.out.printf("aerator first runs at %02d:%02d%n", aerating / 60, aerating % 60);
        }
        SchedulePanel schedule = new SchedulePanel(farm);
        schedule.compare();
        save(schedule, new File(dir, "f1_schedule.png"));
        PumpPanel pumps = new PumpPanel(weather);
        pumps.run();
        save(pumps, new File(dir, "f2_pumps.png"));
        AlarmPanel alarms = new AlarmPanel(farm);
        alarms.play(false);
        save(alarms, new File(dir, "f3_alarms.png"));
        System.out.println("wrote " + dir);
    }

    private static void save(Component c, File file) throws IOException {
        c.setSize(Forms.PORTRAIT);
        layout(c);
        BufferedImage img = new BufferedImage(Forms.PORTRAIT.width, Forms.PORTRAIT.height, BufferedImage.TYPE_INT_RGB);
        c.printAll(img.getGraphics());
        ImageIO.write(img, "png", file);
    }

    private static void layout(Component c) {
        c.doLayout();
        if (c instanceof Container container) {
            for (Component child : container.getComponents()) {
                layout(child);
            }
        }
    }
}
