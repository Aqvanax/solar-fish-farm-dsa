package fishpond;

import fishpond.gui.MainWindow;
import fishpond.sim.Farm;
import fishpond.sim.WeatherYear;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import javax.swing.SwingUtilities;

/** Entry point: opens the GUI (run from the fishpond/ folder: ./run.sh). */
public final class App {

    private App() {
    }

    public static void main(String[] args) throws IOException {
        if (GraphicsEnvironment.isHeadless()) {
            System.err.println("fishpond: no display; run the experiments instead with ./bench.sh");
            return;
        }
        Farm farm = Farm.loadDefault();
        WeatherYear weather = WeatherYear.load(WeatherYear.DEFAULT_FILE);
        SwingUtilities.invokeLater(() -> MainWindow.open(farm, weather));
    }
}
