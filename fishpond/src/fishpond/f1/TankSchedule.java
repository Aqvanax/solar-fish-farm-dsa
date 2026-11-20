package fishpond.f1;

/**
 * A day's plan for one tank: {@code aeratorOn[t]} for every slot t.
 *
 * <p>Contract type (Claude).
 */
public record TankSchedule(boolean[] aeratorOn) {

    public TankSchedule {
        if (aeratorOn == null || aeratorOn.length == 0) {
            throw new IllegalArgumentException("schedule needs at least one slot");
        }
        aeratorOn = aeratorOn.clone();
    }

    @Override
    public boolean[] aeratorOn() {
        return aeratorOn.clone();
    }

    public int slots() {
        return aeratorOn.length;
    }

    public boolean on(int slot) {
        return aeratorOn[slot];
    }

    public static TankSchedule alwaysOn(int slots) {
        boolean[] on = new boolean[slots];
        java.util.Arrays.fill(on, true);
        return new TankSchedule(on);
    }
}
