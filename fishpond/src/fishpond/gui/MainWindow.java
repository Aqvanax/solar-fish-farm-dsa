package fishpond.gui;

import fishpond.sim.Farm;
import fishpond.sim.WeatherYear;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.JTabbedPane;

/** The three tabs: F1 scheduling, F2 pumps, F3 alarms. */
public final class MainWindow {

    private MainWindow() {
    }

    public static JTabbedPane tabs(Farm farm, WeatherYear weather) {
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("F1 Lập lịch máy sục", new SchedulePanel(farm));
        tabs.addTab("F2 Việc dời được", new PumpPanel(weather));
        tabs.addTab("F3 Cảnh báo", new AlarmPanel(farm));
        return tabs;
    }

    public static void open(Farm farm, WeatherYear weather) {
        JFrame frame = new JFrame("Ao cá rô phi điện mặt trời");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setContentPane(tabs(farm, weather));
        frame.setSize(new Dimension(1360, 860));
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    /**
     * Renders each tab after pressing its main button, without a window, to
     * PNG files: {@code java -Djava.awt.headless=true -cp bin fishpond.gui.MainWindow out/}.
     * Used to check the layout and to put screenshots into the report.
     */
    public static void main(String[] args) throws IOException {
        File dir = new File(args.length > 0 ? args[0] : "results/screens");
        dir.mkdirs();
        Farm farm = Farm.loadDefault();
        WeatherYear weather = WeatherYear.load(WeatherYear.DEFAULT_FILE);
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
        c.setSize(1360, 860);
        layout(c);
        BufferedImage img = new BufferedImage(1360, 860, BufferedImage.TYPE_INT_RGB);
        c.printAll(img.getGraphics());
        ImageIO.write(img, "png", file);
    }

    private static void layout(Component c) {
        c.doLayout();
        if (c instanceof java.awt.Container container) {
            for (Component child : container.getComponents()) {
                layout(child);
            }
        }
    }
}
