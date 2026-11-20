package fishpond.f1;

/**
 * A day's plan for every tank: {@code on[tank][slot]}.
 *
 * <p>Contract type (Claude).
 */
public record FarmSchedule(boolean[][] on) {

    public FarmSchedule {
        if (on == null || on.length == 0 || on[0].length == 0) {
            throw new IllegalArgumentException("schedule needs at least one tank and one slot");
        }
        boolean[][] copy = new boolean[on.length][];
        for (int i = 0; i < on.length; i++) {
            if (on[i].length != on[0].length) {
                throw new IllegalArgumentException("all tanks need the same number of slots");
            }
            copy[i] = on[i].clone();
        }
        on = copy;
    }

    @Override
    public boolean[][] on() {
        boolean[][] copy = new boolean[on.length][];
        for (int i = 0; i < on.length; i++) {
            copy[i] = on[i].clone();
        }
        return copy;
    }

    public int tanks() {
        return on.length;
    }

    public int slots() {
        return on[0].length;
    }

    public boolean on(int tank, int slot) {
        return on[tank][slot];
    }

    public TankSchedule tank(int tank) {
        return new TankSchedule(on[tank]);
    }
}
