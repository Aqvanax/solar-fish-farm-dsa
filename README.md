# Solar Fish Farm: Shortest Paths, Max Flow and Streaming Alarms

Course project for **Algorithms and Data Structures** (International University, VNU-HCM, semester 1 2026-27).
Author: aqvanax.

A small tilapia farm (4 tanks, solar panels, one shared battery, time-of-use grid price) is turned into three
algorithmic problems:

| Block | Problem | Algorithms |
|---|---|---|
| F1 | When to run each tank's aerator | Dijkstra on the state graph (lazy heap + hash map); urgency greedy with a priority queue; sequential Dijkstra; exact joint DP as the answer key |
| F2 | Which slots run the deferrable pump jobs for free | Max flow (Edmonds-Karp, BFS paths; DFS paths measured) on a job-slot network; EDF with a priority queue |
| F3 | Early warning on the oxygen sensor stream | Monotonic deque; two heaps with lazy deletion; hysteresis; residual against the F1 model; priority queue of alerts |

Every core algorithm is checked against a brute-force or naive reference, and the experiments compare the
approaches on real 2024 weather for Can Tho.

## Use of AI

This project was developed with **Claude** (Anthropic's AI assistant). Claude wrote most of the code, the tests
and the experiments, under the author's direction; the author chose the topic, set the
requirements, reviewed the results and is responsible for the report and its explanations.

## Layout

```
fishpond/                 the Java project
  src/fishpond/f1 f2 f3   core algorithms
  src/fishpond/sim        farm simulation model
  src/fishpond/baseline   brute-force answer keys and naive versions
  src/fishpond/bench      experiments (write results/ when run)
  src/fishpond/gui        Swing GUI (portrait layout)
  src/practice            small teaching examples
  test/                   JUnit 5 tests
  data/                   2024 hourly weather for Can Tho (Open-Meteo)
  assets/                 CC0 pixel art, see assets/CREDITS.md
```

## Data

`fishpond/data/weather_hourly_cantho_2024.json`: hourly reanalysis weather for Can Tho (grid cell 10.018 N,
105.762 E) for 2024, from the Open-Meteo Historical Weather API, licensed CC BY 4.0, downloaded on 18 Nov 2026:
`https://archive-api.open-meteo.com/v1/archive?latitude=10.03&longitude=105.78&start_date=2024-01-01&end_date=2024-12-31&hourly=temperature_2m,relative_humidity_2m,shortwave_radiation,wind_speed_10m,cloud_cover,precipitation&timezone=Asia%2FBangkok`.
Sprites: CC0 pixel art from OpenGameArt, see `fishpond/assets/CREDITS.md`.

## Run

Java 21. The tests also need the JUnit 5 console launcher (one jar, version 1.12.2). To install it once:

```sh
mkdir -p ~/.local/share/java
curl -L -o ~/.local/share/java/junit-platform-console-standalone.jar \
  https://repo1.maven.org/maven2/org/junit/platform/junit-platform-console-standalone/1.12.2/junit-platform-console-standalone-1.12.2.jar
```

The GUI and the experiments run without it (the compiler only prints a warning).

```sh
cd fishpond
./test.sh      # all 99 tests
./run.sh       # GUI
./bench.sh     # all experiments, creates the folder results/
```

## Commit history

The repository was created on 28 Nov 2026. Earlier commits were rebuilt from the Claude Code session logs:
each file's content at a commit is the real version recovered from the logs (file-history backups and the
recorded Write/Edit calls), committed at the time that version existed; a file changed through shell commands
is taken from disk from its last modification on. Every commit compiles; the latest one is the actual project.
