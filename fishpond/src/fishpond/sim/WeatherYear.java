package fishpond.sim;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hourly weather for one year from the Open-Meteo archive JSON in data/.
 *
 * <p>Open-Meteo conventions: temperature is the instantaneous value at the
 * hour; shortwave radiation is the mean over the PRECEDING hour. So the
 * radiation labelled hour h+1 is what falls during [h, h+1).
 */
public final class WeatherYear {

    public static final Path DEFAULT_FILE = Path.of("data", "weather_hourly_cantho_2024.json");

    private final LocalDateTime start;
    private final double[] airTempC;
    private final double[] radiationWm2;

    private WeatherYear(LocalDateTime start, double[] airTempC, double[] radiationWm2) {
        this.start = start;
        this.airTempC = airTempC;
        this.radiationWm2 = radiationWm2;
    }

    public static WeatherYear load(Path file) throws IOException {
        String json = Files.readString(file);
        List<String> times = stringArray(json, "time");
        double[] temp = numberArray(json, "temperature_2m");
        double[] rad = numberArray(json, "shortwave_radiation");
        if (times.isEmpty() || temp.length != times.size() || rad.length != times.size()) {
            throw new IOException("weather file " + file + ": arrays missing or of unequal length");
        }
        return new WeatherYear(LocalDateTime.parse(times.get(0)), temp, rad);
    }

    /**
     * The same hourly series dated {@code days} later: on day d it returns the
     * weather of day d - days. Shifting by one day gives the persistence
     * forecast "tomorrow looks like today".
     */
    public WeatherYear shiftedByDays(int days) {
        return new WeatherYear(start.plusDays(days), airTempC, radiationWm2);
    }

    public int hours() {
        return airTempC.length;
    }

    public LocalDate firstDay() {
        return start.toLocalDate();
    }

    /** Air temperature at an hour index (0 = first hour in the file). */
    public double airTempAtHour(int hour) {
        return airTempC[clamp(hour)];
    }

    /** Mean irradiance during [hour, hour+1), W/m2. */
    public double radiationDuringHour(int hour) {
        return radiationWm2[clamp(hour + 1)];
    }

    public int hourIndex(LocalDate date) {
        int index = (int) java.time.Duration.between(start, date.atStartOfDay()).toHours();
        if (index < 0 || index >= airTempC.length) {
            throw new IllegalArgumentException(date + " is outside the weather file");
        }
        return index;
    }

    private int clamp(int hour) {
        return Math.max(0, Math.min(airTempC.length - 1, hour));
    }

    private static double[] numberArray(String json, String key) {
        String body = arrayBody(json, key);
        String[] parts = body.split(",");
        double[] out = new double[parts.length];
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i].trim();
            out[i] = p.equals("null") ? Double.NaN : Double.parseDouble(p);
        }
        return out;
    }

    private static List<String> stringArray(String json, String key) {
        List<String> out = new ArrayList<>();
        Matcher m = Pattern.compile("\"([^\"]*)\"").matcher(arrayBody(json, key));
        while (m.find()) {
            out.add(m.group(1));
        }
        return out;
    }

    /** Text between the brackets of {@code "key":[ ... ]} (skips "key":"unit" entries). */
    private static String arrayBody(String json, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\\[([^\\]]*)\\]").matcher(json);
        if (!m.find()) {
            throw new IllegalArgumentException("weather JSON has no array \"" + key + "\"");
        }
        return m.group(1);
    }
}
