package fishpond.sim;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * EVN time-of-use retail price for production, up to 1 kV, from 1/11/2026
 * (QĐ 2892/QĐ-BCT prices, QĐ 963/QĐ-BCT time bands). VND/kWh, before VAT.
 * See data/README.md for how far each number is verified.
 */
public final class EvnTariff {

    public static final double OFF_PEAK = 1274;
    public static final double NORMAL = 1966;
    public static final double PEAK = 3586;

    private static final LocalTime OFF_PEAK_END = LocalTime.of(6, 0);
    private static final LocalTime PEAK_START = LocalTime.of(17, 30);
    private static final LocalTime PEAK_END = LocalTime.of(22, 30);

    private EvnTariff() {
    }

    /** Price in force at the given moment (a slot is priced by its start time). */
    public static double priceAt(LocalDate date, LocalTime time) {
        if (time.isBefore(OFF_PEAK_END)) {
            return OFF_PEAK;
        }
        boolean sunday = date.getDayOfWeek() == DayOfWeek.SUNDAY;
        if (!sunday && !time.isBefore(PEAK_START) && time.isBefore(PEAK_END)) {
            return PEAK;
        }
        return NORMAL;
    }
}
