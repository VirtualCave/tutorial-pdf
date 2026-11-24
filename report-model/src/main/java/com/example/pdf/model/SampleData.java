package com.example.pdf.model;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

/**
 * Builds the report from pseudo-random data with a fixed seed: the same number of lines always gives the same
 * report, so every engine renders identical content and the design tests can compare them.
 */
public final class SampleData {

    /** Lines of the reference document: about four pages of detail table. */
    public static final int DEFAULT_LINES = 100;

    /** The Christmas campaign: the fourth quarter, from October to December. */
    public static final LocalDate QUARTER_START = LocalDate.of(2026, 10, 1);
    public static final String QUARTER = "Q4 2026";
    public static final List<String> REGIONS = List.of("North", "South", "East", "West", "Centre");

    private static final long SEED = 42;
    private static final int QUARTER_DAYS = 92;
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM yy", Locale.ENGLISH);

    private record Product(String name, BigDecimal price) {
    }

    private record Customer(String name, String region) {
    }

    private record Draft(LocalDate date, Customer customer, Product product, int units) {
    }

    private static final List<Product> PRODUCTS = List.of(
            new Product("LED fairy lights 10 m", new BigDecimal("19.90")),
            new Product("Artificial fir tree 180 cm", new BigDecimal("89.90")),
            new Product("Glass bauble set (12 pcs)", new BigDecimal("14.50")),
            new Product("Wooden advent calendar", new BigDecimal("29.90")),
            new Product("Nativity scene 11 figures", new BigDecimal("59.00")),
            new Product("Outdoor light curtain IP44", new BigDecimal("37.80")),
            new Product("Illuminated sleigh 2 m", new BigDecimal("1249.00")),
            new Product("Star tree topper Ø 25 cm", new BigDecimal("21.40")),
            new Product("Christmas wreath 40 cm", new BigDecimal("32.50")),
            new Product("Snow spray 250 ml", new BigDecimal("6.75")));

    private SampleData() {
    }

    public static SalesReport report() {
        return report(DEFAULT_LINES);
    }

    public static SalesReport report(int lineCount) {
        if (lineCount < REGIONS.size()) {
            throw new IllegalArgumentException("at least one line per region is needed: " + lineCount);
        }
        Random random = new Random(SEED);
        List<RegionSales> regions = regions(random, lineCount);
        BigDecimal total = regions.stream().map(RegionSales::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        int units = regions.stream().mapToInt(RegionSales::units).sum();

        double revenueChange = round(-0.03 + random.nextDouble() * 0.15);
        double invoiceChange = round(-0.05 + random.nextDouble() * 0.12);
        double unitsChange = round(-0.06 + random.nextDouble() * 0.14);
        double averageChange = round((1 + revenueChange) / (1 + invoiceChange) - 1);
        BigDecimal average = total.divide(BigDecimal.valueOf(lineCount), 2, RoundingMode.HALF_UP);
        List<Kpi> kpis = List.of(
                new Kpi("Revenue", Formats.money(total), Formats.change(revenueChange), revenueChange >= 0),
                new Kpi("Invoices", Formats.number(lineCount), Formats.change(invoiceChange), invoiceChange >= 0),
                new Kpi("Average invoice", Formats.money(average), Formats.change(averageChange), averageChange >= 0),
                new Kpi("Units sold", Formats.number(units), Formats.change(unitsChange), unitsChange >= 0));

        List<ProductMonthRow> matrix = matrix(random, regions);
        List<String> months = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            months.add(MONTH.format(QUARTER_START.minusMonths(9).plusMonths(i)));
        }
        return new SalesReport(QUARTER, kpis, summary(regions, total, lineCount, revenueChange, matrix),
                insight(regions, total), regions, months, matrix, ChartRenderer.revenueByRegion(regions, QUARTER_START));
    }

    private static List<RegionSales> regions(Random random, int lineCount) {
        List<Customer> customers = customers();
        List<Draft> drafts = new ArrayList<>();
        for (int i = 0; i < lineCount; i++) {
            Customer customer = customers.get(random.nextInt(customers.size()));
            Product product = PRODUCTS.get(random.nextInt(PRODUCTS.size()));
            int maxUnits = product.price().compareTo(BigDecimal.valueOf(500)) > 0 ? 4 : 40;
            drafts.add(new Draft(QUARTER_START.plusDays(random.nextInt(QUARTER_DAYS)), customer, product,
                    1 + random.nextInt(maxUnits)));
        }
        // Invoices are numbered in date order, as an ERP would do; the stable sort keeps same-day lines in order
        drafts.sort(Comparator.comparing(Draft::date));
        Map<String, List<SaleLine>> byRegion = new LinkedHashMap<>();
        REGIONS.forEach(region -> byRegion.put(region, new ArrayList<>()));
        for (int i = 0; i < drafts.size(); i++) {
            Draft d = drafts.get(i);
            String invoice = String.format(Locale.ROOT, "INV-26-%05d", i + 1);
            byRegion.get(d.customer().region()).add(new SaleLine(invoice, d.date(), d.customer().name(),
                    d.product().name(), d.units(), d.product().price()));
        }
        // Customers are drawn at random, so a very small report can leave a region without invoices: the engines
        // would then disagree on whether to print an empty group
        byRegion.forEach((region, lines) -> {
            if (lines.isEmpty()) {
                throw new IllegalArgumentException(lineCount + " lines leave the region " + region + " without invoices");
            }
        });
        return byRegion.entrySet().stream().map(e -> new RegionSales(e.getKey(), List.copyOf(e.getValue()))).toList();
    }

    /** Nine synthetic months followed by the three months of the quarter, computed from the invoice lines. */
    private static List<ProductMonthRow> matrix(Random random, List<RegionSales> regions) {
        List<ProductMonthRow> rows = new ArrayList<>();
        for (Product product : PRODUCTS) {
            BigDecimal[] quarter = new BigDecimal[3];
            for (int m = 0; m < 3; m++) {
                LocalDate month = QUARTER_START.plusMonths(m);
                quarter[m] = regions.stream().flatMap(r -> r.lines().stream())
                        .filter(l -> l.product().equals(product.name()))
                        .filter(l -> l.date().getMonth() == month.getMonth())
                        .map(SaleLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
            }
            BigDecimal monthlyAverage = quarter[0].add(quarter[1]).add(quarter[2])
                    .divide(BigDecimal.valueOf(3), 2, RoundingMode.HALF_UP);
            List<BigDecimal> amounts = new ArrayList<>();
            for (int m = 0; m < 9; m++) {
                BigDecimal factor = BigDecimal.valueOf(0.75 + random.nextDouble() * 0.4);
                amounts.add(monthlyAverage.multiply(factor).setScale(2, RoundingMode.HALF_UP));
            }
            amounts.addAll(List.of(quarter));
            rows.add(new ProductMonthRow(product.name(), List.copyOf(amounts)));
        }
        return rows;
    }

    private static List<String> summary(List<RegionSales> regions, BigDecimal total, int lineCount,
                                        double revenueChange, List<ProductMonthRow> matrix) {
        RegionSales best = regions.stream().max(Comparator.comparing(RegionSales::subtotal)).orElseThrow();
        RegionSales worst = regions.stream().min(Comparator.comparing(RegionSales::subtotal)).orElseThrow();
        ProductMonthRow topProduct = matrix.stream().max(Comparator.comparing(SampleData::quarterAmount)).orElseThrow();
        String first = String.format(Locale.ROOT,
                "%s closed %s with %s of revenue from %s invoices, %s against the Christmas campaign of 2025. "
                        + "%s was the strongest region with %s, %s of the total, "
                        + "and %s the weakest with %s.",
                ReportText.COMPANY, QUARTER, Formats.money(total), Formats.number(lineCount),
                Formats.change(revenueChange), best.region(), Formats.money(best.subtotal()),
                Formats.share(best.subtotal(), total), worst.region(), Formats.money(worst.subtotal()));
        String second = String.format(Locale.ROOT,
                "The product with the highest revenue, %s, brought in %s from October to December. The detail "
                        + "table lists every invoice of the campaign, and the product matrix compares it with the "
                        + "nine months before it.",
                topProduct.product(), Formats.money(quarterAmount(topProduct)));
        return List.of(first, second);
    }

    private static String insight(List<RegionSales> regions, BigDecimal total) {
        List<RegionSales> sorted = regions.stream().sorted(Comparator.comparing(RegionSales::subtotal).reversed()).toList();
        BigDecimal topTwo = sorted.get(0).subtotal().add(sorted.get(1).subtotal());
        return String.format(Locale.ROOT, "The two strongest regions, %s and %s, bring in %s of the revenue of the "
                        + "campaign: their largest orders decide the result more than any other factor.",
                sorted.get(0).region(), sorted.get(1).region(), Formats.share(topTwo, total));
    }

    private static BigDecimal quarterAmount(ProductMonthRow row) {
        return row.amounts().subList(9, 12).stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static double round(double value) {
        return Math.round(value * 1000) / 1000.0;
    }

    /** A line of customers.csv: {@code name;region}, with one of the {@link #REGIONS}. */
    private static Customer customer(String line) {
        String[] parts = line.split(";");
        if (parts.length != 2 || !REGIONS.contains(parts[1].strip())) {
            throw new IllegalStateException("customers.csv: expected 'name;region' with a region of " + REGIONS
                    + ", found '" + line + "'");
        }
        return new Customer(parts[0].strip(), parts[1].strip());
    }

    private static List<Customer> customers() {
        var stream = Objects.requireNonNull(SampleData.class.getResourceAsStream("customers.csv"), "customers.csv");
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            return reader.lines().skip(1).filter(line -> !line.isBlank())
                    .map(SampleData::customer)
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
