///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 25+
//DEPS info.picocli:picocli:4.7.7

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

/**
 * Draws the charts of the results as SVG files from the published tables: docs/results/benchmarks.md (written by
 * jbang benchmark --publish), docs/results/design.md (jbang samples --publish) and docs/results/popularity.csv
 * (jbang popularity --publish). The texts come from docs/charts/labels-es.tsv, in the language of the tutorial.
 * <p>
 * Usage: {@code jbang charts [--out docs/img/charts]}
 */
@Command(name = "charts", mixinStandardHelpOptions = true,
        description = "Draws the result charts as SVG files from the published result tables.")
public class Charts implements Callable<Integer> {

    /** Engine identifiers in the order of the tutorial's tables, with the names the charts print. */
    private static final Map<String, String> ENGINES = new LinkedHashMap<>();

    static {
        ENGINES.put("pdfbox", "PDFBox");
        ENGINES.put("openpdf", "OpenPDF");
        ENGINES.put("itext", "iText");
        ENGINES.put("openhtmltopdf", "OpenHTMLtoPDF");
        ENGINES.put("flying-saucer", "Flying Saucer");
        ENGINES.put("chromium", "Chromium");
        ENGINES.put("jasperreports", "JasperReports");
        ENGINES.put("dynamicreports", "DynamicReports");
        ENGINES.put("fop", "Apache FOP");
    }

    // Validated with the dataviz palette checks: two series hues, a three-step ordinal ramp of the blue, a context gray
    private static final String BLUE = "#3A64B8";
    private static final String MAGENTA = "#C2185B";
    private static final String[] RAMP = {"#9FB4E2", "#3A64B8", "#162B5C"};
    private static final String CONTEXT = "#C9CEDA";
    private static final String INK = "#0A1633";
    private static final String INK_SECONDARY = "#5B6478";
    private static final String GRID = "#E3E6EE";
    private static final String AXIS = "#B9BFCC";
    private static final String FONT = "font-family=\"Segoe UI, Helvetica, Arial, sans-serif\"";

    @Option(names = "--out", defaultValue = "docs/img/charts", description = "Folder of the SVG files (default: ${DEFAULT-VALUE}).")
    Path out;

    private Map<String, String> labels;
    private final DecimalFormat integer = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.forLanguageTag("es-ES")));
    private final DecimalFormat oneDecimal = new DecimalFormat("#,##0.0", DecimalFormatSymbols.getInstance(Locale.forLanguageTag("es-ES")));

    public static void main(String[] args) {
        System.exit(new CommandLine(new Charts()).execute(args));
    }

    @Override
    public Integer call() throws Exception {
        labels = readLabels(Path.of("docs", "charts", "labels-es.tsv"));
        Files.createDirectories(out);
        Map<String, double[]> bench = markdownTable(Path.of("docs", "results", "benchmarks.md"), 6);
        Map<String, double[]> design = markdownTable(Path.of("docs", "results", "design.md"), 8);
        write("scaling.svg", scaling(bench));
        write("small-report.svg", smallReport(bench));
        write("effort.svg", effort(design));
        write("popularity.svg", popularity(Path.of("docs", "results", "popularity.csv")));
        Path variants = Path.of("docs", "results", "variants.md");
        if (Files.exists(variants)) {
            write("variants.svg", variants(markdownTable(variants, 5)));
        }
        return 0;
    }

    // ------------------------------------------------------------------ charts

    /** A dumbbell per engine on a log axis: 100, 1,000 and 5,000 lines, and the growth factor at the right. */
    private String scaling(Map<String, double[]> bench) {
        List<String> order = new ArrayList<>(ENGINES.keySet());
        order.sort(Comparator.comparingDouble(e -> bench.get(e)[2]));
        int rowHeight = 36;
        int top = 112;
        int width = 960;
        double plotLeft = 170;
        double plotRight = 790;
        double min = Math.log10(20);
        double max = Math.log10(50_000);
        int height = top + order.size() * rowHeight + 46;
        Svg svg = new Svg(width, height, labels.get("scaling.title"));
        svg.title(labels.get("scaling.title"), labels.get("scaling.subtitle"));
        legend(svg, 24, 84, List.of(labels.get("scaling.legend.100"), labels.get("scaling.legend.1000"),
                labels.get("scaling.legend.5000")), List.of(RAMP));

        double axisBottom = top + order.size() * rowHeight;
        for (double tick : new double[] {100, 1_000, 10_000}) {
            double x = plotLeft + (Math.log10(tick) - min) / (max - min) * (plotRight - plotLeft);
            svg.line(x, top - 8, x, axisBottom, GRID, 1);
            svg.text(x, axisBottom + 20, tick >= 1_000 ? integer.format(tick / 1_000) + " s" : integer.format(tick) + " ms",
                    12, INK_SECONDARY, "middle", false);
        }
        for (int i = 0; i < order.size(); i++) {
            String engine = order.get(i);
            double[] values = bench.get(engine);
            double y = top + i * rowHeight + rowHeight / 2.0;
            double[] xs = new double[3];
            for (int s = 0; s < 3; s++) {
                xs[s] = plotLeft + (Math.log10(values[s]) - min) / (max - min) * (plotRight - plotLeft);
            }
            svg.text(plotLeft - 70, y + 4, ENGINES.get(engine), 13, INK, "end", false);
            svg.line(xs[0], y, xs[2], y, AXIS, 2);
            for (int s = 0; s < 3; s++) {
                svg.dot(xs[s], y, 5.5, RAMP[s]);
            }
            svg.text(xs[0] - 10, y + 4, ms(values[0]), 12, INK_SECONDARY, "end", false);
            svg.text(xs[2] + 10, y + 4, ms(values[2]), 12, INK_SECONDARY, "start", false);
            svg.text(width - 24, y + 5, "×" + factor(values[2] / values[0]), 14, INK, "end", true);
        }
        return svg.toString();
    }

    /** Three panels for the reference report, one measure each, engines in the same order in all of them. */
    private String smallReport(Map<String, double[]> bench) {
        List<String> order = new ArrayList<>(ENGINES.keySet());
        int rowHeight = 30;
        int top = 116;
        int labelWidth = 130;
        int panelWidth = 250;
        int gap = 36;
        int width = 24 + labelWidth + 3 * panelWidth + 2 * gap + 24;
        int height = top + order.size() * rowHeight + 20;
        Svg svg = new Svg(width, height, labels.get("small.title"));
        svg.title(labels.get("small.title"), labels.get("small.subtitle"));
        String[] titles = {labels.get("small.time"), labels.get("small.memory"), labels.get("small.cold")};
        int[] columns = {0, 3, 4};
        for (int i = 0; i < order.size(); i++) {
            svg.text(24 + labelWidth - 12, top + i * rowHeight + rowHeight / 2.0 + 4, ENGINES.get(order.get(i)), 13, INK, "end", false);
        }
        for (int p = 0; p < 3; p++) {
            double left = 24 + labelWidth + p * (panelWidth + gap);
            int column = columns[p];
            double max = order.stream().mapToDouble(e -> bench.get(e)[column]).max().orElse(1) * 1.25;
            svg.text(left, top - 18, titles[p], 13, INK, "start", true);
            svg.line(left, top - 6, left, top + order.size() * rowHeight, AXIS, 1);
            for (int i = 0; i < order.size(); i++) {
                double value = bench.get(order.get(i))[column];
                double length = value / max * panelWidth;
                double y = top + i * rowHeight + (rowHeight - 18) / 2.0;
                svg.bar(left, y, length, 18, BLUE);
                svg.text(left + length + 6, y + 13, value < 100 ? oneDecimal.format(value) : integer.format(value),
                        12, INK_SECONDARY, "start", false);
            }
        }
        return svg.toString();
    }

    /** Java lines and template lines stacked per engine. */
    private String effort(Map<String, double[]> design) {
        List<String> order = new ArrayList<>(ENGINES.keySet());
        int rowHeight = 32;
        int top = 116;
        double plotLeft = 154;
        double plotWidth = 640;
        int width = 900;
        int height = top + order.size() * rowHeight + 20;
        Svg svg = new Svg(width, height, labels.get("effort.title"));
        svg.title(labels.get("effort.title"), labels.get("effort.subtitle"));
        legend(svg, 24, 88, List.of(labels.get("effort.java"), labels.get("effort.template")), List.of(BLUE, MAGENTA));
        double max = order.stream().mapToDouble(e -> design.get(e)[5] + design.get(e)[6]).max().orElse(1);
        svg.line(plotLeft, top - 6, plotLeft, top + order.size() * rowHeight, AXIS, 1);
        for (int i = 0; i < order.size(); i++) {
            double[] values = design.get(order.get(i));
            double java = values[5] / max * plotWidth;
            double template = values[6] / max * plotWidth;
            double y = top + i * rowHeight + (rowHeight - 18) / 2.0;
            svg.text(plotLeft - 12, y + 13, ENGINES.get(order.get(i)), 13, INK, "end", false);
            svg.bar(plotLeft, y, java, 18, BLUE);
            if (template > 0) {
                // A 2 px gap of the surface colour separates the two segments
                svg.bar(plotLeft + java + 2, y, template, 18, MAGENTA);
            }
            svg.text(plotLeft + java + (template > 0 ? template + 2 : 0) + 6, y + 13,
                    integer.format(values[5]) + (values[6] > 0 ? " + " + integer.format(values[6]) : ""),
                    12, INK_SECONDARY, "start", false);
        }
        return svg.toString();
    }

    /**
     * The configuration of the tutorial against one variant per engine, in three panels (time at 5,000 lines,
     * memory, cold start), each on its own log axis, with the factor of the variant beside each row.
     */
    private String variants(Map<String, double[]> rows) {
        List<String> order = new ArrayList<>();
        for (String engine : ENGINES.keySet()) {
            if (rows.keySet().stream().anyMatch(key -> key.startsWith(engine + " (") && !key.endsWith("(DEFAULT)"))) {
                order.add(engine);
            }
        }
        int rowHeight = 34;
        int top = 124;
        int labelWidth = 220;
        int panelWidth = 230;
        int gap = 46;
        int width = 24 + labelWidth + 3 * panelWidth + 2 * gap + 24;
        int height = top + order.size() * rowHeight + 34;
        Svg svg = new Svg(width, height, labels.get("variants.title"));
        svg.title(labels.get("variants.title"), labels.get("variants.subtitle"));
        legend(svg, 24, 88, List.of(labels.get("variants.legend.default"), labels.get("variants.legend.variant")),
                List.of(RAMP[0], RAMP[2]));
        String[] titles = {labels.get("variants.time"), labels.get("variants.memory"), labels.get("variants.cold")};
        int[] columns = {1, 2, 3};
        for (int i = 0; i < order.size(); i++) {
            svg.text(24 + labelWidth - 12, top + i * rowHeight + rowHeight / 2.0 + 4,
                    labels.get("variant." + order.get(i)), 13, INK, "end", false);
        }
        for (int p = 0; p < 3; p++) {
            double left = 24 + labelWidth + p * (panelWidth + gap);
            double plotWidth = panelWidth - 44;
            int column = columns[p];
            double low = Double.MAX_VALUE;
            double high = 0;
            for (String engine : order) {
                for (double value : new double[] {rows.get(engine + " (DEFAULT)")[column], variantRow(rows, engine)[column]}) {
                    low = Math.min(low, value);
                    high = Math.max(high, value);
                }
            }
            double min = Math.floor(Math.log10(low));
            double max = Math.ceil(Math.log10(high));
            svg.text(left, top - 16, titles[p], 13, INK, "start", true);
            for (double exponent = min; exponent <= max; exponent++) {
                double x = left + (exponent - min) / (max - min) * plotWidth;
                svg.line(x, top - 4, x, top + order.size() * rowHeight, GRID, 1);
                svg.text(x, top + order.size() * rowHeight + 18, integer.format(Math.pow(10, exponent)), 11,
                        INK_SECONDARY, "middle", false);
            }
            for (int i = 0; i < order.size(); i++) {
                double standard = rows.get(order.get(i) + " (DEFAULT)")[column];
                double variant = variantRow(rows, order.get(i))[column];
                double y = top + i * rowHeight + rowHeight / 2.0;
                double x1 = left + (Math.log10(standard) - min) / (max - min) * plotWidth;
                double x2 = left + (Math.log10(variant) - min) / (max - min) * plotWidth;
                svg.line(x1, y, x2, y, AXIS, 2);
                svg.dot(x1, y, 5.5, RAMP[0]);
                svg.dot(x2, y, 5.5, RAMP[2]);
                double ratio = variant / standard;
                String change = Math.abs(ratio - 1) < 0.1 ? "≈" : ratio < 1 ? "÷" + factor(1 / ratio) : "×" + factor(ratio);
                svg.text(left + panelWidth, y + 4, change, 12, INK, "end", true);
            }
        }
        return svg.toString();
    }

    /** The row of the engine's variant, the one that is not DEFAULT. */
    private static double[] variantRow(Map<String, double[]> rows, String engine) {
        return rows.entrySet().stream()
                .filter(e -> e.getKey().startsWith(engine + " (") && !e.getKey().endsWith("(DEFAULT)"))
                .map(Map.Entry::getValue).findFirst().orElseThrow();
    }

    /** Small multiples: one panel per library, its line over the others in gray, on a shared log axis. */
    private String popularity(Path csv) throws IOException {
        List<String> lines = Files.readAllLines(csv);
        String[] header = lines.getFirst().split(",");
        List<Integer> years = new ArrayList<>();
        Map<String, List<Double>> series = new LinkedHashMap<>();
        for (int c = 2; c < header.length; c++) {
            series.put(header[c], new ArrayList<>());
        }
        for (String line : lines.subList(1, lines.size())) {
            String[] cells = line.split(",");
            years.add(Integer.parseInt(cells[0]));
            double all = Double.parseDouble(cells[1]);
            for (int c = 2; c < cells.length; c++) {
                series.get(header[c]).add(Double.parseDouble(cells[c]) / all * 100_000);
            }
        }
        int columns = 3;
        int panelWidth = 280;
        int panelHeight = 150;
        int gapX = 34;
        int gapY = 52;
        int left = 54;
        int top = 96;
        int width = left + columns * panelWidth + (columns - 1) * gapX + 24;
        int rows = (series.size() + columns - 1) / columns;
        int height = top + rows * (panelHeight + gapY) + 10;
        Svg svg = new Svg(width, height, labels.get("popularity.title"));
        svg.title(labels.get("popularity.title"), labels.get("popularity.subtitle"));
        double min = Math.log10(0.1);
        double max = Math.log10(200);
        List<String> names = new ArrayList<>(series.keySet());
        for (int p = 0; p < names.size(); p++) {
            double x0 = left + (p % columns) * (panelWidth + gapX);
            double y0 = top + (p / columns) * (panelHeight + gapY) + 22;
            svg.text(x0, y0 - 10, names.get(p), 13, INK, "start", true);
            for (double tick : new double[] {0.1, 1, 10, 100}) {
                double y = y0 + panelHeight - (Math.log10(tick) - min) / (max - min) * panelHeight;
                svg.line(x0, y, x0 + panelWidth, y, GRID, 1);
                svg.text(x0 - 6, y + 4, tick < 1 ? oneDecimal.format(tick) : integer.format(tick), 11, INK_SECONDARY, "end", false);
            }
            svg.line(x0, y0 + panelHeight, x0 + panelWidth, y0 + panelHeight, AXIS, 1);
            for (int yearIndex : new int[] {0, years.size() - 1}) {
                double x = x0 + yearIndex * panelWidth / (years.size() - 1.0);
                svg.text(x, y0 + panelHeight + 16, String.valueOf(years.get(yearIndex)), 11, INK_SECONDARY,
                        yearIndex == 0 ? "start" : "end", false);
            }
            for (String other : names) {
                if (!other.equals(names.get(p))) {
                    svg.polyline(points(series.get(other), x0, y0, panelWidth, panelHeight, min, max), CONTEXT, 1);
                }
            }
            List<double[]> own = points(series.get(names.get(p)), x0, y0, panelWidth, panelHeight, min, max);
            svg.polyline(own, BLUE, 2);
            if (!own.isEmpty()) {
                double[] first = own.getFirst();
                double[] last = own.getLast();
                svg.dot(first[0], first[1], 4, BLUE);
                svg.dot(last[0], last[1], 4, BLUE);
                // The label belongs to the last year with questions, where the line ends
                List<Double> values = series.get(names.get(p));
                double lastValue = values.reversed().stream().filter(v -> v > 0).findFirst().orElse(0.0);
                svg.text(last[0] - 6, last[1] - 9, oneDecimal.format(lastValue), 11, INK, "end", false);
            }
        }
        return svg.toString();
    }

    /** Points of a series on a log scale; a year without questions breaks the line instead of falling to zero. */
    private static List<double[]> points(List<Double> values, double x0, double y0, double w, double h, double min, double max) {
        List<double[]> points = new ArrayList<>();
        for (int i = 0; i < values.size(); i++) {
            double value = values.get(i);
            if (value <= 0) {
                continue;
            }
            double clamped = Math.max(Math.log10(value), min);
            points.add(new double[] {x0 + i * w / (values.size() - 1), y0 + h - (clamped - min) / (max - min) * h});
        }
        return points;
    }

    private void legend(Svg svg, double x, double y, List<String> names, List<String> colors) {
        double cursor = x;
        for (int i = 0; i < names.size(); i++) {
            svg.dot(cursor + 6, y - 4, 5.5, colors.get(i));
            svg.text(cursor + 18, y, names.get(i), 12, INK_SECONDARY, "start", false);
            cursor += 30 + names.get(i).length() * 7;
        }
    }

    private String ms(double value) {
        return value >= 10_000 ? oneDecimal.format(value / 1_000) + " s" : integer.format(value) + " ms";
    }

    private String factor(double value) {
        return value >= 10 ? integer.format(value) : oneDecimal.format(value);
    }

    // ------------------------------------------------------------------ input and output

    /** The first table of a Markdown file: the numbers of each row, keyed by its first cell. */
    private static Map<String, double[]> markdownTable(Path file, int cells) throws IOException {
        Map<String, double[]> rows = new HashMap<>();
        for (String line : Files.readAllLines(file)) {
            if (!line.startsWith("| ") || line.startsWith("| Engine") || line.startsWith("|---")) {
                if (!rows.isEmpty() && line.isBlank()) {
                    break;
                }
                continue;
            }
            String[] parts = line.split("\\|");
            double[] values = new double[cells];
            for (int i = 1; i < Math.min(parts.length - 1, cells + 1); i++) {
                String cell = parts[i + 1].strip().replace(",", "");
                values[i - 1] = cell.matches("[0-9.]+") ? Double.parseDouble(cell) : Double.NaN;
            }
            rows.put(parts[1].strip(), values);
        }
        return rows;
    }

    private static Map<String, String> readLabels(Path file) throws IOException {
        Map<String, String> labels = new HashMap<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String[] parts = line.split("\t", 2);
            if (parts.length == 2) {
                labels.put(parts[0], parts[1]);
            }
        }
        return labels;
    }

    private void write(String name, String svg) throws IOException {
        Files.writeString(out.resolve(name), svg, StandardCharsets.UTF_8);
        System.out.println("Written " + out.resolve(name));
    }

    /** A minimal SVG writer: a white surface (readable in dark themes too), text in the system sans. */
    private static final class Svg {

        private final StringBuilder body = new StringBuilder();
        private final int width;
        private final int height;
        private final String label;

        Svg(int width, int height, String label) {
            this.width = width;
            this.height = height;
            this.label = label;
        }

        void title(String title, String subtitle) {
            text(24, 34, title, 18, INK, "start", true);
            text(24, 58, subtitle, 13, INK_SECONDARY, "start", false);
        }

        void text(double x, double y, String text, int size, String color, String anchor, boolean bold) {
            body.append(String.format(Locale.ROOT, "<text x=\"%.1f\" y=\"%.1f\" font-size=\"%d\" fill=\"%s\" text-anchor=\"%s\"%s>%s</text>%n",
                    x, y, size, color, anchor, bold ? " font-weight=\"600\"" : "", escape(text)));
        }

        void line(double x1, double y1, double x2, double y2, String color, double width) {
            body.append(String.format(Locale.ROOT, "<line x1=\"%.1f\" y1=\"%.1f\" x2=\"%.1f\" y2=\"%.1f\" stroke=\"%s\" stroke-width=\"%.1f\" stroke-linecap=\"round\"/>%n",
                    x1, y1, x2, y2, color, width));
        }

        /** A dot with a 2 px ring of the surface colour, so overlapping dots stay apart. */
        void dot(double x, double y, double radius, String color) {
            body.append(String.format(Locale.ROOT, "<circle cx=\"%.1f\" cy=\"%.1f\" r=\"%.1f\" fill=\"%s\" stroke=\"#FFFFFF\" stroke-width=\"2\"/>%n",
                    x, y, radius, color));
        }

        /** A horizontal bar: square at the baseline, a 4 px rounded data end. */
        void bar(double x, double y, double length, double thickness, String color) {
            double r = Math.min(4, length / 2);
            body.append(String.format(Locale.ROOT,
                    "<path d=\"M%.1f %.1f H%.1f Q%.1f %.1f %.1f %.1f V%.1f Q%.1f %.1f %.1f %.1f H%.1f Z\" fill=\"%s\"/>%n",
                    x, y, x + length - r, x + length, y, x + length, y + r, y + thickness - r, x + length, y + thickness,
                    x + length - r, y + thickness, x, color));
        }

        void polyline(List<double[]> points, String color, double width) {
            if (points.size() < 2) {
                return;
            }
            StringBuilder path = new StringBuilder();
            for (double[] p : points) {
                path.append(String.format(Locale.ROOT, "%.1f,%.1f ", p[0], p[1]));
            }
            body.append(String.format(Locale.ROOT, "<polyline points=\"%s\" fill=\"none\" stroke=\"%s\" stroke-width=\"%.1f\" stroke-linejoin=\"round\" stroke-linecap=\"round\"/>%n",
                    path.toString().strip(), color, width));
        }

        private static String escape(String text) {
            return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        }

        @Override
        public String toString() {
            return String.format(Locale.ROOT, "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%d\" height=\"%d\" viewBox=\"0 0 %d %d\" %s role=\"img\" aria-label=\"%s\">%n",
                    width, height, width, height, FONT, escape(label))
                    + "<rect width=\"100%\" height=\"100%\" fill=\"#FFFFFF\"/>\n" + body + "</svg>\n";
        }
    }
}
