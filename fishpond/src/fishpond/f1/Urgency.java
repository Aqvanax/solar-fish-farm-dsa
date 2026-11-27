package fishpond.f1;

/**
 * Urgency of a tank = slots left before its oxygen ends a slot below the
 * threshold if its aerator stays off from {@code slot} on. 0 means "off now
 * already ends this slot below". Used by the greedy (b), the sequential order
 * (a) and, in F3, as the time left to rescue a tank.
 */
public final class Urgency {

    private Urgency() {
    }

    /** O(T) walk; returns {@code slots() - slot} when the tank never drops below. */
    public static int slotsLeft(FarmDayModel model, int tank, int slot, int level) {
        int current = level;
        for (int t = slot; t < model.slots(); t++) {
            current = model.nextOxygenLevel(tank, t, current, false);
            if (model.belowThreshold(current)) {
                return t - slot;
            }
        }
        return model.slots() - slot;
    }

    /** Same walk for one tank on its own model. */
    public static int slotsLeft(TankDayModel model, int slot, int level) {
        int current = level;
        for (int t = slot; t < model.slots(); t++) {
            current = model.nextOxygenLevel(t, current, false);
            if (model.belowThreshold(current)) {
                return t - slot;
            }
        }
        return model.slots() - slot;
    }
}
