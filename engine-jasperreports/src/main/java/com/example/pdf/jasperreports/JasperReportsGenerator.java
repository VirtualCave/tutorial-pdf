package com.example.pdf.jasperreports;

import java.awt.color.ColorSpace;
import java.awt.color.ICC_Profile;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import com.example.pdf.model.Formats;
import com.example.pdf.model.Kpi;
import com.example.pdf.model.PdfGenerator;
import com.example.pdf.model.ProductMonthRow;
import com.example.pdf.model.RegionSales;
import com.example.pdf.model.ReportAssets;
import com.example.pdf.model.ReportText;
import com.example.pdf.model.SaleLine;
import com.example.pdf.model.SalesReport;
import com.example.pdf.model.Section;

import net.sf.jasperreports.engine.DefaultJasperReportsContext;
import net.sf.jasperreports.engine.JREmptyDataSource;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.JasperReportsContext;
import net.sf.jasperreports.engine.data.JRMapCollectionDataSource;
import net.sf.jasperreports.engine.util.JRLoader;
import net.sf.jasperreports.export.SimpleExporterInput;
import net.sf.jasperreports.export.SimpleOutputStreamExporterOutput;
import net.sf.jasperreports.pdf.JRPdfExporter;
import net.sf.jasperreports.pdf.SimplePdfExporterConfiguration;
import net.sf.jasperreports.pdf.type.PdfaConformanceEnum;

/**
 * The report filled from JRXML templates: a report book ({@code Book.jrxml}) whose parts are one template per
 * section. The templates hold the layout; this class only turns the model into parameters and data sources.
 */
public final class JasperReportsGenerator implements PdfGenerator {

    private static final String TEMPLATES = "com/example/pdf/jasperreports/";
    private static final List<String> PARTS = List.of("Cover", "Contents", "Summary", "Regions", "Detail", "Matrix", "Notes");
    private static Path sharedIccProfile;

    /** Where the compiled templates come from. */
    public enum Variant {
        /** Compiled from the JRXML when the generator is created. */
        DEFAULT,
        /** Loaded from the .jasper files that jasperreports-maven-plugin compiled during the build. */
        PRECOMPILED
    }

    private final JasperReportsContext context = DefaultJasperReportsContext.getInstance();
    private final Variant variant;
    private final JasperReport book;
    private final Map<String, Object> compiledParts = new HashMap<>();
    private final Path iccProfile;

    public JasperReportsGenerator() throws JRException, IOException {
        this(Variant.DEFAULT);
    }

    /**
     * Compiles the eight templates once, or loads them already compiled. Compiling turns every expression into Java
     * code and runs a Java compiler, which takes far longer than filling a report: a generator that compiles per
     * document pays it each time, and even once it weighs on the first document of a fresh JVM.
     */
    public JasperReportsGenerator(Variant variant) throws JRException, IOException {
        this.variant = variant;
        book = template("Book");
        for (String part : PARTS) {
            compiledParts.put(part.toUpperCase(Locale.ROOT) + "_REPORT", template(part));
        }
        iccProfile = sharedIccProfile();
    }

    /**
     * PDF/A requires an output intent, and Jasper reads its ICC profile from a location: the sRGB profile of the JDK,
     * written to one temporary file per JVM, shared by every generator and deleted when the JVM exits.
     */
    private static synchronized Path sharedIccProfile() throws IOException {
        if (sharedIccProfile == null) {
            Path file = Files.createTempFile("srgb", ".icc");
            file.toFile().deleteOnExit();
            Files.write(file, ICC_Profile.getInstance(ColorSpace.CS_sRGB).getData());
            sharedIccProfile = file;
        }
        return sharedIccProfile;
    }

    @Override
    public String name() {
        return "jasperreports";
    }

    @Override
    public void generate(SalesReport report, OutputStream out) throws JRException {
        Map<String, Object> parameters = new HashMap<>(compiledParts);
        parameters.put("TEXTS", texts(report));
        // Data sources are read once: they are created for every document
        parameters.put("KPI_DATA", new JRMapCollectionDataSource(kpis(report)));
        parameters.put("REGION_DATA", new JRMapCollectionDataSource(regions(report)));
        parameters.put("DETAIL_DATA", new JRMapCollectionDataSource(lines(report)));
        parameters.put("MATRIX_DATA", new JRMapCollectionDataSource(matrix(report)));
        JasperPrint print = JasperFillManager.getInstance(context).fill(book, parameters, new JREmptyDataSource(1));

        JRPdfExporter exporter = new JRPdfExporter(context);
        exporter.setExporterInput(new SimpleExporterInput(print));
        exporter.setExporterOutput(new SimpleOutputStreamExporterOutput(out));
        exporter.setConfiguration(configuration(report));
        exporter.exportReport();
    }

    private SimplePdfExporterConfiguration configuration(SalesReport report) {
        SimplePdfExporterConfiguration configuration = new SimplePdfExporterConfiguration();
        configuration.setMetadataTitle(ReportText.documentTitle(report));
        configuration.setMetadataAuthor(ReportText.AUTHOR);
        configuration.setMetadataSubject(ReportText.TITLE + " - " + ReportText.SUBTITLE);
        configuration.setMetadataKeywords(ReportText.KEYWORDS);
        // setTagged(true) fails in JasperReports 7 Community: its default tagger answers "Tagged PDF export is not
        // supported". Without tags there is no PDF/UA and no PDF/A level A, so level U is the best it can declare.
        // The tag language still becomes the document language (/Lang) of an untagged PDF.
        configuration.setTagLanguage(ReportText.LANGUAGE);
        configuration.setPdfaConformance(PdfaConformanceEnum.PDFA_2U);
        configuration.setIccProfilePath(iccProfile.toString());
        return configuration;
    }

    // ------------------------------------------------------------------ parameters and data sources

    /** Every text and image of the report, passed to all the parts: each part declares the ones it prints. */
    private static Map<String, Object> texts(SalesReport report) {
        Map<String, Object> texts = new HashMap<>();
        texts.put("HEADER", ReportText.header());
        texts.put("QUARTER", report.quarter());
        texts.put("CONFIDENTIAL", ReportText.CONFIDENTIAL);

        texts.put("LOGO", ReportAssets.logoPng());
        for (ReportAssets.Decoration decoration : ReportAssets.Decoration.values()) {
            texts.put(decoration.name(), decoration.png());
        }
        texts.put("GREETING", ReportText.GREETING);
        texts.put("COMPANY", ReportText.COMPANY);
        texts.put("TITLE", ReportText.TITLE);
        texts.put("SUBTITLE_LINE", report.quarter() + " · " + ReportText.SUBTITLE);
        texts.put("PREPARED_BY", ReportText.PREPARED_BY);
        texts.put("CONTENTS", ReportText.CONTENTS);

        texts.put("SUMMARY_HEADING", Section.SUMMARY.heading());
        texts.put("SUMMARY", report.summary());
        texts.put("INSIGHT_TITLE", ReportText.INSIGHT_TITLE);
        texts.put("INSIGHT", report.insight());

        texts.put("REGIONS_HEADING", Section.REGIONS.heading());
        texts.put("REGIONS_INTRO", ReportText.REGIONS_INTRO);
        texts.put("CHART", report.chartPng());
        texts.put("CHART_CAPTION", ReportText.CHART_CAPTION);
        texts.put("REGION_COLUMNS", ReportText.REGION_COLUMNS);
        texts.put("REGION_TOTALS", List.of(ReportText.GRAND_TOTAL, Formats.number(report.lineCount()),
                Formats.number(report.units()), Formats.money(report.grandTotal()),
                Formats.share(report.grandTotal(), report.grandTotal())));

        texts.put("DETAIL_HEADING", Section.DETAIL.heading());
        texts.put("DETAIL_INTRO", ReportText.DETAIL_INTRO);
        texts.put("DETAIL_COLUMNS", ReportText.DETAIL_COLUMNS);
        texts.put("GRAND_TOTAL", ReportText.GRAND_TOTAL);
        texts.put("TOTAL_UNITS", Formats.number(report.units()));
        texts.put("TOTAL_AMOUNT", Formats.money(report.grandTotal()));

        texts.put("MATRIX_HEADING", Section.MATRIX.heading());
        texts.put("MATRIX_INTRO", ReportText.MATRIX_INTRO);
        List<String> columns = new ArrayList<>();
        columns.add(ReportText.MATRIX_PRODUCT_COLUMN);
        columns.addAll(report.months());
        columns.add(ReportText.TOTAL_COLUMN);
        texts.put("MATRIX_COLUMNS", columns);
        List<String> totals = new ArrayList<>();
        totals.add(ReportText.TOTAL_COLUMN);
        report.monthTotals().forEach(total -> totals.add(Formats.wholeMoney(total)));
        totals.add(Formats.wholeMoney(report.matrixTotal()));
        texts.put("MATRIX_TOTALS", totals);

        texts.put("NOTES_HEADING", Section.NOTES.heading());
        texts.put("NOTES", ReportText.NOTES);
        texts.put("NOTE_BULLETS", ReportText.NOTE_BULLETS);
        texts.put("DASHBOARD_TEXT", ReportText.DASHBOARD_TEXT);
        texts.put("DASHBOARD_URL", ReportText.DASHBOARD_URL);
        return texts;
    }

    private static List<Map<String, ?>> kpis(SalesReport report) {
        List<Map<String, ?>> rows = new ArrayList<>();
        for (Kpi kpi : report.kpis()) {
            rows.add(Map.of("label", kpi.label(), "value", kpi.value(), "change", kpi.change(),
                    "positive", kpi.positive()));
        }
        return rows;
    }

    private static List<Map<String, ?>> regions(SalesReport report) {
        List<Map<String, ?>> rows = new ArrayList<>();
        List<RegionSales> regions = report.regions();
        for (int i = 0; i < regions.size(); i++) {
            RegionSales r = regions.get(i);
            rows.add(Map.of("region", r.region(), "invoices", Formats.number(r.lines().size()),
                    "units", Formats.number(r.units()), "revenue", Formats.money(r.subtotal()),
                    "share", Formats.share(r.subtotal(), report.grandTotal()), "shade", i % 2 == 1));
        }
        return rows;
    }

    /** One record per invoice; each carries its region's header and subtotal for the group bands. */
    private static List<Map<String, ?>> lines(SalesReport report) {
        List<Map<String, ?>> rows = new ArrayList<>();
        for (RegionSales region : report.regions()) {
            List<SaleLine> lines = region.lines();
            for (int i = 0; i < lines.size(); i++) {
                SaleLine line = lines.get(i);
                Map<String, Object> row = new HashMap<>();
                row.put("region", region.region());
                row.put("regionHeader", ReportText.regionHeader(region));
                row.put("invoice", line.invoice());
                row.put("date", Formats.date(line.date()));
                row.put("customer", line.customer());
                row.put("product", line.product());
                row.put("units", String.valueOf(line.units()));
                row.put("unitPrice", Formats.money(line.unitPrice()));
                row.put("amount", Formats.money(line.amount()));
                row.put("shade", i % 2 == 1);
                row.put("subtotalLabel", ReportText.subtotal(region.region()));
                row.put("subtotalUnits", Formats.number(region.units()));
                row.put("subtotalAmount", Formats.money(region.subtotal()));
                rows.add(row);
            }
        }
        return rows;
    }

    private static List<Map<String, ?>> matrix(SalesReport report) {
        List<Map<String, ?>> rows = new ArrayList<>();
        List<ProductMonthRow> matrix = report.matrix();
        for (int r = 0; r < matrix.size(); r++) {
            ProductMonthRow product = matrix.get(r);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("product", product.product());
            for (int m = 0; m < product.amounts().size(); m++) {
                row.put("m" + m, Formats.wholeMoney(product.amounts().get(m)));
            }
            row.put("total", Formats.wholeMoney(product.total()));
            row.put("shade", r % 2 == 1);
            rows.add(row);
        }
        return rows;
    }

    private JasperReport template(String template) throws JRException {
        String path = TEMPLATES + template + (variant == Variant.PRECOMPILED ? ".jasper" : ".jrxml");
        try (InputStream in = Objects.requireNonNull(getClass().getClassLoader().getResourceAsStream(path), path)) {
            return variant == Variant.PRECOMPILED ? (JasperReport) JRLoader.loadObject(in)
                    : JasperCompileManager.getInstance(context).compile(in);
        } catch (IOException e) {
            throw new JRException("cannot read " + path, e);
        }
    }
}
