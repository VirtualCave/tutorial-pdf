///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 25+
//DEPS info.picocli:picocli:4.7.7
//DEPS com.fasterxml.jackson.core:jackson-databind:2.23.0

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

/**
 * Runs the JMH benchmarks of every engine, each in the classpath of its own module (the engines bring
 * incompatible versions of the same libraries), and prints the median of the runs.
 * <p>
 * Usage: {@code jbang benchmark [--engines pdfbox,itext] [--runs 3] [--lines 100,1000,5000] [--quick] [--publish]}
 */
@Command(name = "benchmark", mixinStandardHelpOptions = true,
        description = "Runs the JMH benchmarks of every engine in its own classpath and prints the median of the runs.")
public class Benchmark implements Callable<Integer> {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Option(names = "--engines", split = ",", description = "Engines to measure (default: every engine-* module).")
    List<String> engines;

    @Option(names = "--runs", defaultValue = "3", description = "Times each benchmark runs, in a fresh JVM each time (default: ${DEFAULT-VALUE}).")
    int runs;

    @Option(names = "--lines", split = ",", defaultValue = "100,1000,5000",
            description = "Lines of the detail table to measure (default: ${DEFAULT-VALUE}).")
    List<String> lines;

    @Option(names = "--cold-forks", defaultValue = "3",
            description = "Fresh JVMs per run for the cold start, which measures one document each (default: ${DEFAULT-VALUE}).")
    int coldForks;

    @Option(names = "--quick", description = "One short iteration per benchmark and 100 lines: a smoke test of the setup, not a measurement.")
    boolean quick;

    @Option(names = "--skip-build", description = "Use the classes of the last build.")
    boolean skipBuild;

    @Option(names = "--variants", split = ",",
            description = "Configurations to compare, for engines whose benchmark declares a 'variant' parameter, e.g. DEFAULT,UNTAGGED.")
    List<String> variants;

    @Option(names = "--publish", description = "Also write the tables to docs/results/benchmarks.md, the versioned results.")
    boolean publish;

    public static void main(String[] args) {
        System.exit(new CommandLine(new Benchmark()).execute(args));
    }

    @Override
    public Integer call() throws Exception {
        if (!Files.exists(Path.of("pom.xml"))) {
            System.err.println("Run it from the root of the repository.");
            return 1;
        }
        List<String> selected = engines != null ? engines : discoverEngines();
        if (quick) {
            runs = 1;
            lines = List.of("100");
            coldForks = 1;
        }
        Path raw = Path.of("target", "benchmarks");
        Files.createDirectories(raw);

        Map<String, String> classpaths = new LinkedHashMap<>();
        if (!skipBuild && run(mvn(), "-B", "-ntp", "-q", "install", "-DskipTests", "-am", "-pl", modules(selected)) != 0) {
            return 1;
        }
        for (String engine : selected) {
            classpaths.put(engine, classpath(engine));
        }

        printEnvironment();
        List<String> failures = new ArrayList<>();
        // Run 1 of every engine, then run 2 of every engine...: noise on the machine spreads over all engines
        for (int r = 1; r <= runs; r++) {
            for (String engine : selected) {
                List<String> warm = new ArrayList<>(List.of("\\.warm$", "-p", "lines=" + String.join(",", lines),
                        "-prof", "gc", "-f", "1", "-rf", "json", "-rff", raw.resolve(engine + "-warm-" + r + ".json").toString()));
                List<String> cold = new ArrayList<>(List.of("\\.coldStart$", "-p", "lines=100", "-f", String.valueOf(coldForks),
                        "-rf", "json", "-rff", raw.resolve(engine + "-cold-" + r + ".json").toString()));
                if (quick) {
                    warm.addAll(List.of("-wi", "1", "-w", "1", "-i", "1", "-r", "1"));
                }
                if (variants != null) {
                    warm.addAll(List.of("-p", "variant=" + String.join(",", variants)));
                    cold.addAll(List.of("-p", "variant=" + String.join(",", variants)));
                }
                System.out.printf(Locale.ROOT, "%n== %s, run %d of %d%n", engine, r, runs);
                if (jmh(classpaths.get(engine), warm) != 0) {
                    failures.add(engine + " warm, run " + r);
                }
                if (jmh(classpaths.get(engine), cold) != 0) {
                    failures.add(engine + " coldStart, run " + r);
                }
            }
        }

        String report = report(selected, raw);
        System.out.println();
        System.out.print(report);
        if (!failures.isEmpty()) {
            // A failed run leaves no JSON file and its cells print as "-": never publish such a table
            System.out.println("Failed JMH runs, nothing published: " + failures);
            return 1;
        }
        if (publish && variants == null) {
            // The tables carry every run; the raw JMH files stay in target/benchmarks
            Path results = Path.of("docs", "results");
            Files.createDirectories(results);
            Files.writeString(results.resolve("benchmarks.md"), report, StandardCharsets.UTF_8);
            System.out.println("Written to " + results.toAbsolutePath());
        }
        return 0;
    }

    /** Median of the runs per engine and size, then every run, so the reader sees how much they vary. */
    private String report(List<String> selected, Path raw) throws IOException {
        StringBuilder median = new StringBuilder("| Engine |");
        lines.forEach(l -> median.append(" ").append(l).append(" lines (ms) |"));
        median.append(" Memory per document, ").append(lines.getFirst()).append(" lines (MB) | Cold start (ms) |\n|---|");
        lines.forEach(l -> median.append("---:|"));
        median.append("---:|---:|\n");
        StringBuilder all = new StringBuilder("| Engine | Lines | Runs (ms) | Spread |\n|---|---:|---|---:|\n");

        for (String row : rows(selected, raw)) {
            String engine = row.contains(" ") ? row.substring(0, row.indexOf(' ')) : row;
            String variant = row.contains(" ") ? row.substring(row.indexOf('(') + 1, row.length() - 1) : "";
            Map<String, List<Double>> times = new TreeMap<>(Comparator.comparingInt(Integer::parseInt));
            Map<String, List<Double>> memory = new TreeMap<>(Comparator.comparingInt(Integer::parseInt));
            List<Double> cold = new ArrayList<>();
            for (int r = 1; r <= runs; r++) {
                for (JsonNode result : read(raw.resolve(engine + "-warm-" + r + ".json"))) {
                    if (variants != null && !result.path("params").path("variant").asText("").equals(variant)) {
                        continue;
                    }
                    String size = result.path("params").path("lines").asText();
                    times.computeIfAbsent(size, k -> new ArrayList<>()).add(result.path("primaryMetric").path("score").asDouble());
                    double bytes = result.path("secondaryMetrics").path("gc.alloc.rate.norm").path("score").asDouble();
                    memory.computeIfAbsent(size, k -> new ArrayList<>()).add(bytes / 1024 / 1024);
                }
                for (JsonNode result : read(raw.resolve(engine + "-cold-" + r + ".json"))) {
                    if (variants == null || result.path("params").path("variant").asText("").equals(variant)) {
                        cold.add(result.path("primaryMetric").path("score").asDouble());
                    }
                }
            }
            engine = row;
            median.append("| ").append(engine).append(" |");
            for (String size : lines) {
                median.append(" ").append(format(median(times.get(size)))).append(" |");
                List<Double> values = times.getOrDefault(size, List.of());
                if (!values.isEmpty()) {
                    double min = values.stream().mapToDouble(Double::doubleValue).min().orElse(0);
                    double max = values.stream().mapToDouble(Double::doubleValue).max().orElse(0);
                    String spread = min > 0 ? String.format(Locale.ROOT, "%.0f %%", (max - min) / min * 100) : "-";
                    all.append(String.format(Locale.ROOT, "| %s | %s | %s | %s |%n", engine, size,
                            values.stream().map(Benchmark::format).collect(Collectors.joining(" / ")), spread));
                }
            }
            median.append(" ").append(format(median(memory.get(lines.getFirst())))).append(" | ")
                    .append(format(median(cold))).append(" |\n");
        }
        return median + "\n" + all;
    }

    /**
     * One row per engine, or per engine and variant ({@code itext (UNTAGGED)}) with --variants. Without it every
     * benchmark runs its default variant only, and the row keeps the plain engine name.
     */
    private List<String> rows(List<String> selected, Path raw) throws IOException {
        if (variants == null) {
            return selected;
        }
        List<String> rows = new ArrayList<>();
        for (String engine : selected) {
            List<String> found = new ArrayList<>();
            for (JsonNode result : read(raw.resolve(engine + "-warm-1.json"))) {
                String variant = result.path("params").path("variant").asText("");
                if (!found.contains(variant)) {
                    found.add(variant);
                }
            }
            if (found.isEmpty()) {
                found.add("");
            }
            found.forEach(variant -> rows.add(variant.isEmpty() ? engine : engine + " (" + variant + ")"));
        }
        return rows;
    }

    /**
     * JMH passes the JVM arguments of this process on to its forks. The logging format leaves out the timestamp that
     * java.util.logging (JasperReports, PDFBox) writes in the machine's locale, which is not always valid UTF-8.
     */
    private int jmh(String classpath, List<String> arguments) throws IOException, InterruptedException {
        List<String> command = new ArrayList<>(List.of(java(), "-Djava.awt.headless=true",
                "-Djava.util.logging.SimpleFormatter.format=%4$s:%3$s:%5$s%6$s%n", "-cp", classpath,
                "org.openjdk.jmh.Main"));
        command.addAll(arguments);
        return run(command.toArray(String[]::new));
    }

    /** The module's classes and tests (where JMH generated the harness) plus its whole test classpath. */
    private static String classpath(String engine) throws IOException, InterruptedException {
        Path module = Path.of("engine-" + engine);
        Path file = module.resolve("target").resolve("benchmark.classpath").toAbsolutePath();
        if (run(mvn(), "-B", "-ntp", "-q", "-pl", module.toString(), "dependency:build-classpath",
                "-Dmdep.includeScope=test", "-Dmdep.outputFile=" + file) != 0) {
            throw new IllegalStateException("cannot resolve the classpath of " + module);
        }
        String separator = System.getProperty("path.separator");
        return module.resolve("target/test-classes").toAbsolutePath() + separator
                + module.resolve("target/classes").toAbsolutePath() + separator + Files.readString(file).strip();
    }

    private static void printEnvironment() {
        Runtime runtime = Runtime.getRuntime();
        String cpu = System.getenv().getOrDefault("PROCESSOR_IDENTIFIER", System.getProperty("os.arch"));
        System.out.printf(Locale.ROOT, "Java %s (%s), %s, %d logical CPUs (%s), max heap %d MB%n",
                System.getProperty("java.version"), System.getProperty("java.vm.name"), System.getProperty("os.name"),
                runtime.availableProcessors(), cpu, runtime.maxMemory() / 1024 / 1024);
    }

    private static JsonNode read(Path file) throws IOException {
        return Files.exists(file) ? JSON.readTree(file.toFile()) : JSON.createArrayNode();
    }

    private static double median(List<Double> values) {
        if (values == null || values.isEmpty()) {
            return Double.NaN;
        }
        List<Double> sorted = values.stream().sorted().toList();
        int middle = sorted.size() / 2;
        return sorted.size() % 2 == 1 ? sorted.get(middle) : (sorted.get(middle - 1) + sorted.get(middle)) / 2;
    }

    private static String format(double value) {
        if (Double.isNaN(value)) {
            return "-";
        }
        return value >= 100 ? String.format(Locale.ROOT, "%,.0f", value) : String.format(Locale.ROOT, "%.1f", value);
    }

    private static List<String> discoverEngines() throws IOException {
        try (Stream<Path> dirs = Files.list(Path.of(""))) {
            return dirs.map(p -> p.getFileName().toString()).filter(n -> n.startsWith("engine-"))
                    .filter(n -> Files.exists(Path.of(n, "pom.xml"))).map(n -> n.substring("engine-".length()))
                    .sorted().toList();
        }
    }

    private static String modules(List<String> engines) {
        return engines.stream().map(e -> "engine-" + e).collect(Collectors.joining(","));
    }

    /** The java of the JVM running this script, so the benchmarks run on the same JDK. */
    private static String java() {
        return ProcessHandle.current().info().command().orElse("java");
    }

    private static int run(String... command) throws IOException, InterruptedException {
        return new ProcessBuilder(command).inheritIO().start().waitFor();
    }

    /** ProcessBuilder does not find .cmd files without the extension on Windows. */
    static String mvn() {
        return System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win") ? "mvn.cmd" : "mvn";
    }
}
