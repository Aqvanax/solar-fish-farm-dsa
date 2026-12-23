package fishpond.f3;

import fishpond.baseline.SlidingTrend;
import fishpond.f1.TankDayModel;
import fishpond.f1.Urgency;
import java.util.Optional;

/**
 * Tier 1 and tier 3 of the alarm for one tank, one reading per minute.
 *
 * <ul>
 *   <li>Tier 1: sliding median of the readings (spikes cannot move it) into a
 *       LOW {@link Hysteresis} at the threshold.</li>
 *   <li>Tier 3: residual = reading − what the F1 model expected; its sliding
 *       median into a second LOW hysteresis. Evening oxygen falls are in the
 *       model, so they do not raise it; a broken aerator does, while oxygen
 *       is still above the threshold.</li>
 *   <li>Kind of fault (brief table): aerator power ~0 while planned on →
 *       failed; otherwise the residual trend over the last 30 minutes tells a
 *       slow steady drift (sensor) from a fast drop (unknown). A 60-minute
 *       trend is too long: a fast drop is caught 10 to 25 minutes after it
 *       starts, so most of the line would still be flat.</li>
 * </ul>
 * Missing readings (NaN) are skipped; a sensor that stays silent raises no alarm. Amortised O(log h) per reading, h = values stored in the heaps.
 */
public final class TankMonitor {

    /** Thresholds below are [ASSUMED]; tuned against the sensor noise of SensorStream (±3 %). */
    public record Settings(int medianWindow, double tier1ClearMarginMgL, double residualRaiseMgL,
            double residualClearMgL, int trendWindow, double driftMaxMgLPerHour, double powerOnKw) {

        public static Settings defaults() {
            return new Settings(15, 0.3, -0.6, -0.3, 30, 1.0, 0.05);
        }
    }

    private static final int MINUTES_PER_SLOT = 15;

    private final int tank;
    private final TankDayModel model;
    private final Settings settings;
    private final SlidingMedian reading;
    private final SlidingMedian residual;
    private final SlidingTrend residualTrend;
    private final Hysteresis tier1;
    private final Hysteresis tier3;
    /** True while the open tier 3 alarm only says "check the sensor". */
    private boolean onlyDriftOpen;

    public TankMonitor(int tank, TankDayModel model, Settings settings) {
        this.tank = tank;
        this.model = model;
        this.settings = settings;
        this.reading = new TwoHeapMedian(settings.medianWindow());
        this.residual = new TwoHeapMedian(settings.medianWindow());
        this.residualTrend = new SlidingTrend(settings.trendWindow());
        double threshold = model.oxygenThresholdMgL();
        this.tier1 = new Hysteresis(Hysteresis.Direction.LOW, threshold,
                threshold + settings.tier1ClearMarginMgL());
        this.tier3 = new Hysteresis(Hysteresis.Direction.LOW, settings.residualRaiseMgL(),
                settings.residualClearMgL());
    }

    /**
     * Feeds one minute. Returns an alert only on the minute an alarm switches
     * on (tier 3 is checked first; tier 1 reports when tier 3 is quiet or only
     * suspects sensor drift, so low oxygen is never hidden by "check the sensor").
     */
    public Optional<Alert> update(int minute, double readingMgL, double expectedMgL,
            double aeratorPowerKw, boolean plannedOn) {
        if (Double.isNaN(readingMgL)) {
            return Optional.empty();
        }
        reading.add(readingMgL);
        double r = readingMgL - expectedMgL;
        residual.add(r);
        residualTrend.add(r);

        boolean tier3Was = tier3.isAlarm();
        boolean tier1Was = tier1.isAlarm();
        boolean tier3Now = tier3.update(residual.median());
        boolean tier1Now = tier1.update(reading.median());
        if (tier3Now && !tier3Was) {
            Alert.Kind kind = classify(aeratorPowerKw, plannedOn);
            onlyDriftOpen = kind == Alert.Kind.SENSOR_DRIFT;
            boolean lowJustNow = tier1Now && !tier1Was;
            if (!(onlyDriftOpen && lowJustNow)) {
                return Optional.of(alert(minute, 3, kind));
            }
        }
        if (tier1Now && !tier1Was && (!tier3Now || onlyDriftOpen)) {
            return Optional.of(alert(minute, 1, Alert.Kind.LOW_OXYGEN));
        }
        return Optional.empty();
    }

    public boolean tier1Alarm() {
        return tier1.isAlarm();
    }

    public boolean tier3Alarm() {
        return tier3.isAlarm();
    }

    private Alert.Kind classify(double aeratorPowerKw, boolean plannedOn) {
        if (plannedOn && aeratorPowerKw < settings.powerOnKw()) {
            return Alert.Kind.AERATOR_FAILED;
        }
        double perHour = Math.abs(residualTrend.slope()) * 60.0;
        return perHour <= settings.driftMaxMgLPerHour() ? Alert.Kind.SENSOR_DRIFT
                : Alert.Kind.FAST_DROP_UNKNOWN;
    }

    private Alert alert(int minute, int tier, Alert.Kind kind) {
        int slot = Math.min(minute / MINUTES_PER_SLOT, model.slots() - 1);
        int slots = Urgency.slotsLeft(model, slot, nearestLevel(reading.median()));
        return new Alert(tank, minute, tier, kind, slots * MINUTES_PER_SLOT);
    }

    private int nearestLevel(double mgL) {
        int best = 0;
        for (int level = 1; level < model.oxygenLevels(); level++) {
            if (Math.abs(model.oxygenMgL(level) - mgL) < Math.abs(model.oxygenMgL(best) - mgL)) {
                best = level;
            }
        }
        return best;
    }
}
