///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 25+
//DEPS info.picocli:picocli:4.7.7
//DEPS org.apache.pdfbox:pdfbox:3.0.8

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.Callable;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

/**
 * Builds every engine, runs its design tests and collects what they produced: the PDF, a sheet with all its pages,
 * the same page side by side for every engine, and a summary table (pages, size, standards, lines of code).
 * <p>
 * Usage: {@code jbang samples [--engines openhtmltopdf,pdfbox] [--skip-build] [--publish]}
 */
@Command(name = "samples", mixinStandardHelpOptions = true,
        description = "Builds every engine, runs its design tests and collects the PDFs, page images and a summary table.")
public class Samples implements Callable<Integer> {

    /** The pages compared side by side: the text that identifies each one, and its file name. */
    private static final Map<String, String> COMPARED_PAGES = new LinkedHashMap<>();

    static {
        COMPARED_PAGES.put("Quarterly Sales Report", "cover");
        COMPARED_PAGES.put("1. Executive summary", "summary");
        COMPARED_PAGES.put("3. Sales detail", "detail");
        COMPARED_PAGES.put("4. Product sales by month", "matrix");
    }

    @Option(names = "--engines", split = ",", description = "Engines to include (default: every engine-* module).")
    List<String> engines;

    @Option(names = "--skip-build", description = "Reuse the PDFs of the last build instead of running the tests.")
    boolean skipBuild;

    @Option(names = "--publish", description = "Write to docs/ (the versioned samples) instead of target/samples.")
    boolean publish;

    /**
     * PDFBox logs through java.util.logging: harmless font warnings, with a timestamp in the machine's locale.
     * Kept in a field because java.util.logging only holds loggers weakly.
     */
    private static final Logger PDFBOX_LOGGER = Logger.getLogger("org.apache");

    public static void main(String[] args) {
        PDFBOX_LOGGER.setLevel(Level.SEVERE);
        System.exit(new CommandLine(new Samples()).execute(args));
    }

    @Override
    public Integer call() throws Exception {
        if (!Files.exists(Path.of("pom.xml"))) {
            System.err.println("Run it from the root of the repository.");
            return 1;
        }
        List<String> selected = engines != null ? engines : discoverEngines();
        boolean failed = false;
        if (!skipBuild) {
            // The PDF of an earlier build would otherwise stand in for an engine whose tests no longer run
            for (String engine : selected) {
                Files.deleteIfExists(Path.of("engine-" + engine, "target", "report.pdf"));
                Files.deleteIfExists(Path.of("engine-" + engine, "target", "design-report.properties"));
            }
            List<String> modules = selected.stream().map(e -> "engine-" + e).toList();
            failed = run(mvn(), "-B", "-ntp", "-q", "-fae", "install", "-am", "-pl", String.join(",", modules)) != 0;
            if (failed) {
                System.out.println("Some design tests failed: the summary shows the engines whose PDF exists.");
            }
        }
        if (failed && publish) {
            System.out.println("Nothing published: the versioned samples must come from a build whose tests pass.");
            return 1;
        }

        Path out = publish ? Path.of("docs") : Path.of("target", "samples");
        Files.createDirectories(out.resolve("samples"));
        Files.createDirectories(out.resolve("img").resolve("pages"));
        Files.createDirectories(out.resolve("results"));

        List<String> rows = new ArrayList<>();
        Map<String, List<BufferedImage>> compared = new LinkedHashMap<>();
        COMPARED_PAGES.values().forEach(id -> compared.put(id, new ArrayList<>()));
        List<String> labels = new ArrayList<>();
        for (String engine : selected) {
            Path pdf = Path.of("engine-" + engine, "target", "report.pdf");
            Path report = Path.of("engine-" + engine, "target", "design-report.properties");
            if (!Files.exists(pdf) || !Files.exists(report)) {
                System.out.printf(Locale.ROOT, "%-14s no PDF: its design tests did not run%n", engine);
                continue;
            }
            Files.copy(pdf, out.resolve("samples").resolve(engine + ".pdf"), StandardCopyOption.REPLACE_EXISTING);
            try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
                ImageIO.write(sheet(document), "png", out.resolve("img").resolve("pages").resolve(engine + ".png").toFile());
                labels.add(engine);
                for (Map.Entry<String, String> page : COMPARED_PAGES.entrySet()) {
                    compared.get(page.getValue()).add(page(document, page.getKey()));
                }
            }
            rows.add(summaryRow(engine, load(report)));
        }
        for (Map.Entry<String, List<BufferedImage>> entry : compared.entrySet()) {
            ImageIO.write(grid(entry.getValue(), labels), "png",
                    out.resolve("img").resolve("compare-" + entry.getKey() + ".png").toFile());
        }

        String table = "| Engine | Pages | KB | PDF/A | PDF/UA-1 | Tagged | Java lines | Template lines |\n"
                + "|---|---:|---:|---|---|---|---:|---:|\n" + String.join("\n", rows) + "\n";
        Files.writeString(out.resolve("results").resolve("design.md"), table, StandardCharsets.UTF_8);
        System.out.println();
        System.out.print(table);
        System.out.println();
        System.out.println("Written to " + out.toAbsolutePath());
        // The table still helps to see which engines work, but a failed build must not look like a success
        return failed ? 1 : 0;
    }

    private static String summaryRow(String engine, Properties report) throws IOException {
        Path module = Path.of("engine-" + engine);
        long java = codeLines(module.resolve("src/main/java"));
        long templates = codeLines(module.resolve("src/main/resources"));
        if (Files.readString(module.resolve("pom.xml")).contains("<artifactId>report-html</artifactId>")) {
            // The HTML engines share one template and stylesheet
            templates += codeLines(Path.of("report-html", "src", "main", "resources"));
        }
        String pdfA = "none".equals(report.getProperty("pdfA")) ? "no"
                : report.getProperty("pdfA") + ("true".equals(report.getProperty("pdfAValid")) ? " valid"
                : " (" + report.getProperty("pdfAFailedRules") + " rules fail)");
        String pdfUa = "true".equals(report.getProperty("pdfUaValid")) ? "valid"
                : "no (" + report.getProperty("pdfUaFailedRules") + " rules fail)";
        return String.format(Locale.ROOT, "| %s | %s | %d | %s | %s | %s | %d | %d |", engine,
                report.getProperty("pages"), Long.parseLong(report.getProperty("bytes")) / 1024, pdfA, pdfUa,
                "true".equals(report.getProperty("tagged")) ? "yes" : "no", java, templates);
    }

    /** Lines that are not blank and not comments, in Java, templates and stylesheets. */
    private static long codeLines(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) {
            return 0;
        }
        try (Stream<Path> files = Files.walk(dir)) {
            long total = 0;
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                String name = file.getFileName().toString();
                if (name.matches(".*\\.(java|html|css|xsl|jrxml|xml|xconf|properties)")) {
                    total += Files.readAllLines(file).stream().map(String::strip)
                            .filter(l -> !l.isEmpty() && !l.startsWith("//") && !l.startsWith("*")
                                    && !l.startsWith("/*") && !l.startsWith("<!--") && !l.startsWith("#"))
                            .count();
                }
            }
            return total;
        }
    }

    /** All the pages of a document in rows of five thumbnails. */
    private static BufferedImage sheet(PDDocument document) throws IOException {
        PDFRenderer renderer = new PDFRenderer(document);
        int cell = 360;
        int columns = 5;
        int pages = document.getNumberOfPages();
        int rows = (pages + columns - 1) / columns;
        BufferedImage sheet = new BufferedImage(columns * cell, rows * cell, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        g.setColor(new Color(0xDDE1E8));
        g.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        for (int i = 0; i < pages; i++) {
            BufferedImage page = renderer.renderImageWithDPI(i, 30, ImageType.RGB);
            int x = i % columns * cell + (cell - page.getWidth()) / 2;
            int y = i / columns * cell + (cell - page.getHeight()) / 2;
            g.drawImage(page, x, y, null);
        }
        g.dispose();
        return sheet;
    }

    /** The first page whose text contains {@code marker}, or a blank page when the engine has none. */
    private static BufferedImage page(PDDocument document, String marker) throws IOException {
        PDFTextStripper stripper = new PDFTextStripper();
        for (int i = 0; i < document.getNumberOfPages(); i++) {
            stripper.setStartPage(i + 1);
            stripper.setEndPage(i + 1);
            if (i != 1 && stripper.getText(document).contains(marker)) {
                return new PDFRenderer(document).renderImageWithDPI(i, 45, ImageType.RGB);
            }
        }
        return new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
    }

    /** The same page of every engine, three per row, each one under the engine's name. */
    private static BufferedImage grid(List<BufferedImage> pages, List<String> labels) {
        int cellWidth = pages.stream().mapToInt(BufferedImage::getWidth).max().orElse(1) + 20;
        int cellHeight = pages.stream().mapToInt(BufferedImage::getHeight).max().orElse(1) + 50;
        int columns = Math.min(3, Math.max(1, pages.size()));
        int rows = (pages.size() + columns - 1) / columns;
        BufferedImage grid = new BufferedImage(columns * cellWidth, Math.max(1, rows) * cellHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = grid.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, grid.getWidth(), grid.getHeight());
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 22));
        for (int i = 0; i < pages.size(); i++) {
            int x = i % columns * cellWidth + 10;
            int y = i / columns * cellHeight;
            g.setColor(new Color(0x0A1633));
            g.drawString(labels.get(i), x, y + 32);
            g.drawImage(pages.get(i), x, y + 42, null);
            g.setColor(new Color(0x8A93A6));
            g.drawRect(x, y + 42, pages.get(i).getWidth() - 1, pages.get(i).getHeight() - 1);
        }
        g.dispose();
        return grid;
    }

    private static List<String> discoverEngines() throws IOException {
        try (Stream<Path> dirs = Files.list(Path.of(""))) {
            return dirs.map(p -> p.getFileName().toString()).filter(n -> n.startsWith("engine-"))
                    .filter(n -> Files.exists(Path.of(n, "pom.xml"))).map(n -> n.substring("engine-".length()))
                    .sorted().toList();
        }
    }

    private static Properties load(Path file) throws IOException {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        return properties;
    }

    private static int run(String... command) throws IOException, InterruptedException {
        System.out.println("> " + String.join(" ", command));
        return new ProcessBuilder(command).inheritIO().start().waitFor();
    }

    /** ProcessBuilder does not find .cmd files without the extension on Windows. */
    static String mvn() {
        return System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win") ? "mvn.cmd" : "mvn";
    }
}
