package fishpond.sim;

/**
 * Score of a schedule on a discretised model, ordered: fewer slots below the
 * threshold first, then lower cost.
 */
public record DiscreteScore(int slotsBelow, double costVnd, double gridKwh)
        implements Comparable<DiscreteScore> {

    /** Costs closer than this are treated as equal. */
    public static final double COST_EPS = 1e-6;

    @Override
    public int compareTo(DiscreteScore o) {
        if (slotsBelow != o.slotsBelow) {
            return Integer.compare(slotsBelow, o.slotsBelow);
        }
        if (Math.abs(costVnd - o.costVnd) <= COST_EPS) {
            return 0;
        }
        return Double.compare(costVnd, o.costVnd);
    }
}
