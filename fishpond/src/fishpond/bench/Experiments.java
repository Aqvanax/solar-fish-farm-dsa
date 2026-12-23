package fishpond.bench;

import fishpond.sim.Farm;
import fishpond.sim.WeatherYear;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Runs every experiment for the report and writes results/RESULTS.md plus one
 * CSV per table. Usage: {@code ./bench.sh} (or {@code ./bench.sh f2} for one group).
 */
public final class Experiments {

    private Experiments() {
    }

    public static void main(String[] args) throws IOException {
        String only = args.length > 0 ? args[0] : "all";
        Path out = Path.of("results");
        Files.createDirectories(out);
        Farm farm = Farm.loadDefault();
        StringBuilder md = new StringBuilder("# Experiment results\n\nRun at "
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                + ", Java " + Runtime.version() + ", " + Runtime.getRuntime().availableProcessors()
                + " CPUs. Times are wall-clock on this machine, for relative comparison only.\n\n");

        if (only.equals("all") || only.equals("f1")) {
            F1Experiments f1 = new F1Experiments(farm);
            write(md, out, "f1_1_battery_levels", f1.batteryLevels());
            write(md, out, "f1_2_farm_schedulers", f1.farmSchedulers());
            write(md, out, "f1_3_exact_answer_key", f1.exactAnswerKey());
            write(md, out, "f1_4_exact_scaling", f1.exactScaling());
            write(md, out, "f1_5_tank_orders", f1.tankOrders());
            F1ScalingExperiments f1b = new F1ScalingExperiments(farm, WeatherYear.load(WeatherYear.DEFAULT_FILE));
            write(md, out, "f1_6_tank_scaling", f1b.tankScaling());
            write(md, out, "f1_7_money_vs_kwh", f1b.moneyVsKwh());
            write(md, out, "f1_8_rolling_horizon", new F1RollingExperiment(farm).rolling());
            write(md, out, "f1_10_rolling_sequential", new F1RollingExperiment(farm).rollingSequential());
        }
        if (only.equals("all") || only.equals("f1") || only.equals("checks")) {
            F1AnswerKeyChecks checks = new F1AnswerKeyChecks(farm);
            write(md, out, "f1_11_short_windows", checks.shortWindows());
            write(md, out, "f1_12_monotone_slot", checks.monotoneSlotEquation());
        }
        if (only.equals("all") || only.equals("f2")) {
            F2Experiments f2 = new F2Experiments(WeatherYear.load(WeatherYear.DEFAULT_FILE));
            write(md, out, "f2_1_real_farms", f2.realFarms());
            write(md, out, "f2_2_edf_counterexamples", f2.edfCounterexamples());
            write(md, out, "f2_3_scaling", f2.scaling());
        }
        if (only.equals("all") || only.equals("f3")) {
            F3Experiments f3 = new F3Experiments(farm);
            write(md, out, "f3_1_structures", f3.structures());
            write(md, out, "f3_2_alarm_tiers", f3.alarmTiers());
            write(md, out, "f3_3_year_throughput", new F3ThroughputExperiment(farm).throughput());
        }
        if (only.equals("all") || only.equals("f3") || only.equals("plans")) {
            write(md, out, "f3_5_alarm_on_every_plan", new F3PlanExperiment(farm).alarmOnEveryPlan());
        }
        if (only.equals("all") || only.equals("choice")) {
            MethodChoiceExperiments c = new MethodChoiceExperiments(farm, WeatherYear.load(WeatherYear.DEFAULT_FILE));
            write(md, out, "f1_9_dag_vs_dijkstra", c.dagVersusDijkstra());
            write(md, out, "f2_4_bfs_vs_dfs_paths", c.bfsVersusDfsPaths());
            write(md, out, "f3_4_heaps_vs_trees", c.heapsVersusTrees());
        }
        String name = only.equals("all") ? "RESULTS.md" : "RESULTS_" + only + ".md";
        Files.writeString(out.resolve(name), md);
        System.out.println("wrote " + out.resolve(name) + " and " + List.of(out.toFile().list()).size() + " files");
    }

    private static void write(StringBuilder md, Path out, String name, Table t) throws IOException {
        System.out.println("done " + name);
        t.writeCsv(out.resolve(name + ".csv"));
        md.append(t.markdown());
    }
}
