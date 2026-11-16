///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 25+
//DEPS info.picocli:picocli:4.7.7
//DEPS com.fasterxml.jackson.core:jackson-databind:2.23.0

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.zip.GZIPInputStream;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

/**
 * Counts the Stack Overflow questions of each library per year, and the questions of the whole site, through the
 * public Stack Exchange API. Maven Central publishes no download history, so questions are the longest public
 * series of how much each library is used.
 * <p>
 * Usage: {@code jbang popularity [--from 2016] [--to 2025] [--publish]}
 */
@Command(name = "popularity", mixinStandardHelpOptions = true,
        description = "Counts the Stack Overflow questions of each library per year (Stack Exchange API).")
public class Popularity implements Callable<Integer> {

    /**
     * The queries of each library, at most two. A query with several tags (separated by ;) counts the questions that
     * carry all of them. A library with two queries counts the questions of either: both, minus the questions both
     * queries match. iText has two tags; Chromium has no Java-specific tag, so it counts PDF questions about the two
     * browser drivers, in any language.
     */
    private static final Map<String, List<String>> LIBRARIES = new LinkedHashMap<>();

    static {
        LIBRARIES.put("PDFBox", List.of("pdfbox"));
        LIBRARIES.put("OpenPDF", List.of("openpdf"));
        LIBRARIES.put("iText", List.of("itext", "itext7"));
        LIBRARIES.put("OpenHTMLtoPDF", List.of("openhtmltopdf"));
        LIBRARIES.put("Flying Saucer", List.of("flying-saucer"));
        LIBRARIES.put("Chromium", List.of("puppeteer;pdf", "playwright;pdf"));
        LIBRARIES.put("JasperReports", List.of("jasper-reports"));
        LIBRARIES.put("DynamicReports", List.of("dynamic-reports"));
        LIBRARIES.put("Apache FOP", List.of("apache-fop"));
    }

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @Option(names = "--from", defaultValue = "2016", description = "First year (default: ${DEFAULT-VALUE}).")
    int from;

    @Option(names = "--to", defaultValue = "2025", description = "Last year, the last complete one (default: ${DEFAULT-VALUE}).")
    int to;

    @Option(names = "--publish", description = "Write docs/results/popularity.csv, the versioned data, instead of target/popularity.csv.")
    boolean publish;

    @Option(names = "--key", description = "A Stack Apps key: 10,000 requests a day instead of the 300 an IP gets without one.")
    String key;

    @Option(names = "--refresh", description = "Ask the API again instead of reusing the answers cached in target/.")
    boolean refresh;

    /** Answers already received, by URL: a run costs about 140 requests, so a second run reuses them. */
    private static final Path CACHE = Path.of("target", "stackexchange-cache.json");
    private final Map<String, Long> cache = new LinkedHashMap<>();

    /** The daily quota of the API ran out: the run cannot finish today without a key. */
    private static final class QuotaExceeded extends IOException {
        QuotaExceeded(String message) {
            super(message);
        }
    }

    public static void main(String[] args) {
        System.exit(new CommandLine(new Popularity()).execute(args));
    }

    @Override
    public Integer call() throws Exception {
        if (!refresh && Files.exists(CACHE)) {
            JSON.readTree(CACHE.toFile()).properties().forEach(e -> cache.put(e.getKey(), e.getValue().asLong()));
        }
        try {
            return count();
        } catch (QuotaExceeded e) {
            System.err.println(e.getMessage());
            return 1;
        } finally {
            Files.createDirectories(CACHE.getParent());
            JSON.writeValue(CACHE.toFile(), cache);
        }
    }

    private int count() throws IOException, InterruptedException {
        StringBuilder csv = new StringBuilder("year,all_questions");
        LIBRARIES.keySet().forEach(name -> csv.append(',').append(name));
        csv.append('\n');
        for (int year = from; year <= to; year++) {
            long start = LocalDate.of(year, 1, 1).atStartOfDay().toEpochSecond(ZoneOffset.UTC);
            long end = LocalDate.of(year + 1, 1, 1).atStartOfDay().toEpochSecond(ZoneOffset.UTC) - 1;
            List<Long> row = new ArrayList<>();
            row.add(total(null, start, end));
            for (List<String> queries : LIBRARIES.values()) {
                long count = total(queries.getFirst(), start, end);
                if (queries.size() == 2) {
                    // Questions that match both queries would otherwise count twice
                    Set<String> both = new LinkedHashSet<>(List.of(queries.get(0).split(";")));
                    both.addAll(List.of(queries.get(1).split(";")));
                    count += total(queries.get(1), start, end) - total(String.join(";", both), start, end);
                }
                row.add(count);
            }
            csv.append(year);
            row.forEach(value -> csv.append(',').append(value));
            csv.append('\n');
            System.out.printf(Locale.ROOT, "%d: %s%n", year, row);
        }
        Path out = publish ? Path.of("docs", "results", "popularity.csv") : Path.of("target", "popularity.csv");
        Files.createDirectories(out.getParent());
        Files.writeString(out, csv, StandardCharsets.UTF_8);
        System.out.println("Written to " + out.toAbsolutePath());
        return 0;
    }

    /** Questions created between two instants, with all the given tags (or any question when tags is null). */
    private long total(String tags, long fromDate, long toDate) throws IOException, InterruptedException {
        String url = "https://api.stackexchange.com/2.3/questions?site=stackoverflow&filter=total"
                + "&fromdate=" + fromDate + "&todate=" + toDate
                + (tags == null ? "" : "&tagged=" + URLEncoder.encode(tags, StandardCharsets.UTF_8));
        Long cached = cache.get(url);
        if (cached != null) {
            return cached;
        }
        String request = key == null ? url : url + "&key=" + URLEncoder.encode(key, StandardCharsets.UTF_8);
        HttpResponse<InputStream> response = HTTP.send(HttpRequest.newBuilder(URI.create(request))
                        .header("Accept-Encoding", "gzip").build(),
                HttpResponse.BodyHandlers.ofInputStream());
        boolean gzip = response.headers().firstValue("Content-Encoding").orElse("").contains("gzip");
        try (InputStream body = gzip ? new GZIPInputStream(response.body()) : response.body()) {
            JsonNode json = JSON.readTree(body);
            if ("throttle_violation".equals(json.path("error_name").asText())) {
                throw new QuotaExceeded("The Stack Exchange API refused the request: " + json.path("error_message").asText()
                        + ". Without --key an IP gets about 300 requests a day; the answers received so far are cached in "
                        + CACHE + " and the next run reuses them.");
            }
            if (!json.has("total")) {
                throw new IOException("unexpected answer for " + url + ": " + json);
            }
            if (json.has("backoff")) {
                // The API asks clients to wait before the next request to the same method
                Thread.sleep(json.get("backoff").asLong() * 1000);
            }
            long total = json.get("total").asLong();
            cache.put(url, total);
            return total;
        }
    }
}
