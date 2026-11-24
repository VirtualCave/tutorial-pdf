package com.example.pdf.testkit;

import static com.example.pdf.testkit.PdfFacts.normalize;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.data.Offset;

import com.example.pdf.model.Formats;
import com.example.pdf.model.RegionSales;
import com.example.pdf.model.ReportAssets;
import com.example.pdf.model.ReportText;
import com.example.pdf.model.SaleLine;
import com.example.pdf.model.SalesReport;
import com.example.pdf.model.SampleData;
import com.example.pdf.model.Section;

/**
 * The design every engine must reproduce, written as checks on what the PDF contains. Soft assertions report
 * every broken rule of a document at once, instead of stopping at the first one.
 */
public final class DesignContract {

    private static final double A4_SHORT = 595.28;
    private static final double A4_LONG = 841.89;
    private static final double TOLERANCE = 1.5;
    private static final Pattern INVOICE = Pattern.compile("INV-26-\\d{5}");

    private DesignContract() {
    }

    /** All the rules, for the reference document of {@link SampleData#DEFAULT_LINES} lines. */
    public static void verify(PdfFacts pdf, SalesReport report) {
        SoftAssertions soft = new SoftAssertions();
        pages(soft, pdf, report);
        cover(soft, pdf, report);
        headersAndFooters(soft, pdf, report);
        contents(soft, pdf);
        texts(soft, pdf, report);
        detailTable(soft, pdf, report);
        matrix(soft, pdf, report);
        resources(soft, pdf, report);
        soft.assertAll();
    }

    /** The rules that must hold for any amount of data: no line lost or repeated, and correct page numbers. */
    public static void verifyLargeReport(PdfFacts pdf, SalesReport report) {
        SoftAssertions soft = new SoftAssertions();
        headersAndFooters(soft, pdf, report);
        detailTable(soft, pdf, report);
        soft.assertAll();
    }

    private static void pages(SoftAssertions soft, PdfFacts pdf, SalesReport report) {
        if (report.lineCount() == SampleData.DEFAULT_LINES) {
            soft.assertThat(pdf.pageCount()).as("page count").isBetween(8, 12);
        }
        for (int i = 0; i < pdf.pageCount(); i++) {
            double[] size = pdf.pageSizes().get(i);
            double shortSide = Math.min(size[0], size[1]);
            double longSide = Math.max(size[0], size[1]);
            soft.assertThat(shortSide).as("page %d short side (A4)", i + 1).isCloseTo(A4_SHORT, within());
            soft.assertThat(longSide).as("page %d long side (A4)", i + 1).isCloseTo(A4_LONG, within());
        }
        soft.assertThat(pdf.landscape(0)).as("the cover is portrait").isFalse();
        int matrixPage = firstPageWith(pdf, Section.MATRIX.heading(), 2);
        soft.assertThat(matrixPage).as("page of the product matrix").isNotNegative();
        if (matrixPage >= 0) {
            soft.assertThat(pdf.landscape(matrixPage)).as("the product matrix is on a landscape page").isTrue();
            soft.assertThat(pdf.landscape(matrixPage - 1)).as("the page before the matrix is portrait").isFalse();
        }
    }

    private static void cover(SoftAssertions soft, PdfFacts pdf, SalesReport report) {
        String cover = pdf.pageTexts().getFirst();
        soft.assertThat(cover).as("cover").contains(ReportText.TITLE, ReportText.COMPANY, report.quarter(),
                ReportText.PREPARED_BY, ReportText.CONFIDENTIAL, ReportText.GREETING);
        soft.assertThat(cover).as("the cover has no footer").doesNotContain("Page 1 of");
    }

    private static void headersAndFooters(SoftAssertions soft, PdfFacts pdf, SalesReport report) {
        int pages = pdf.pageCount();
        for (int i = 1; i < pages; i++) {
            String text = pdf.pageTexts().get(i);
            soft.assertThat(text).as("header and footer of page %d", i + 1)
                    .contains(ReportText.pageOf(i + 1, pages), normalize(ReportText.header()), report.quarter(),
                            ReportText.CONFIDENTIAL);
        }
    }

    /** The contents page lists every section with the page where it really starts, and links to it. */
    private static void contents(SoftAssertions soft, PdfFacts pdf) {
        String contents = pdf.pageTexts().get(1);
        soft.assertThat(contents).as("contents page").contains(ReportText.CONTENTS);
        int previous = 0;
        for (Section section : Section.values()) {
            int actual = firstPageWith(pdf, section.heading(), 2) + 1;
            soft.assertThat(actual).as("%s starts after the previous section", section.heading()).isGreaterThan(previous);
            previous = actual;
            Matcher entry = Pattern.compile(Pattern.quote(section.heading()) + "[ .]*(\\d+)").matcher(contents);
            boolean listed = entry.find();
            soft.assertThat(listed).as("contents entry with a page number: %s", section.heading()).isTrue();
            if (listed) {
                soft.assertThat(Integer.parseInt(entry.group(1))).as("page number of %s in the contents", section.heading())
                        .isEqualTo(actual);
            }
        }
        long linksOnContents = pdf.linkPages().stream().filter(page -> page == 1).count();
        soft.assertThat(linksOnContents).as("internal links on the contents page").isGreaterThanOrEqualTo(Section.values().length);
    }

    private static void texts(SoftAssertions soft, PdfFacts pdf, SalesReport report) {
        String all = pdf.allText();
        report.summary().forEach(p -> soft.assertThat(all).as("summary paragraph").contains(normalize(p)));
        soft.assertThat(all).as("insight box").contains(ReportText.INSIGHT_TITLE, normalize(report.insight()));
        report.kpis().forEach(kpi -> soft.assertThat(all).as("KPI %s", kpi.label()).contains(kpi.label(), kpi.value(), kpi.change()));
        soft.assertThat(all).as("chart caption").contains(ReportText.CHART_CAPTION);
        ReportText.NOTES.forEach(note -> soft.assertThat(all).as("note (typography and Unicode)").contains(normalize(note)));
        ReportText.NOTE_BULLETS.forEach(b -> soft.assertThat(all).as("bullet").contains(normalize(b)));
        soft.assertThat(all).as("dashboard link text").contains(ReportText.DASHBOARD_TEXT);
        for (RegionSales region : report.regions()) {
            soft.assertThat(all).as("regions table").contains(Formats.share(region.subtotal(), report.grandTotal()));
        }
    }

    /**
     * Every invoice exactly once and in order, the column headers repeated on each page of the table, and the
     * subtotals and grand total. A row lost or duplicated at a page break shows up here.
     */
    private static void detailTable(SoftAssertions soft, PdfFacts pdf, SalesReport report) {
        List<String> expected = report.regions().stream().flatMap(r -> r.lines().stream()).map(SaleLine::invoice).toList();
        List<String> found = new ArrayList<>();
        for (int i = 0; i < pdf.pageCount(); i++) {
            String text = pdf.pageTexts().get(i);
            Matcher matcher = INVOICE.matcher(text);
            boolean hasInvoices = false;
            while (matcher.find()) {
                found.add(matcher.group());
                hasInvoices = true;
            }
            if (hasInvoices) {
                soft.assertThat(text).as("column headers repeated on page %d", i + 1)
                        .contains(ReportText.DETAIL_COLUMNS.toArray(String[]::new));
            }
        }
        soft.assertThat(found).as("invoices in the detail table").containsExactlyElementsOf(expected);

        String all = pdf.allText();
        report.regions().stream().flatMap(r -> r.lines().stream()).map(SaleLine::customer).distinct()
                .forEach(customer -> soft.assertThat(all).as("customer name (Unicode)").contains(normalize(customer)));
        for (RegionSales region : report.regions()) {
            soft.assertThat(all).as("group header").contains(ReportText.regionHeader(region));
            soft.assertThat(all).as("subtotal row").contains(ReportText.subtotal(region.region()), Formats.money(region.subtotal()));
        }
        soft.assertThat(all).as("grand total").contains(ReportText.GRAND_TOTAL, Formats.money(report.grandTotal()));
    }

    private static void matrix(SoftAssertions soft, PdfFacts pdf, SalesReport report) {
        int page = firstPageWith(pdf, Section.MATRIX.heading(), 2);
        if (page < 0) {
            return;
        }
        String text = pdf.pageTexts().get(page);
        soft.assertThat(text).as("month columns").contains(report.months().toArray(String[]::new));
        soft.assertThat(text).as("matrix total").contains(Formats.wholeMoney(report.matrixTotal()));
        report.matrix().forEach(row -> soft.assertThat(text).as("matrix row").contains(normalize(row.product()),
                Formats.wholeMoney(row.total())));
    }

    private static void resources(SoftAssertions soft, PdfFacts pdf, SalesReport report) {
        soft.assertThat(pdf.notEmbeddedFonts()).as("fonts that are not embedded").isEmpty();
        soft.assertThat(pdf.fonts()).as("fonts").isNotEmpty().allMatch(name -> name.contains("NotoSans"),
                "is Noto Sans");
        // The logo, the chart and the five decorations; an engine may embed a decoration more than once
        soft.assertThat(pdf.images()).as("images (logo, chart and the five decorations)")
                .isGreaterThanOrEqualTo(2 + ReportAssets.Decoration.values().length);
        soft.assertThat(pdf.uris()).as("external links").contains(ReportText.DASHBOARD_URL);
        for (Section section : Section.values()) {
            soft.assertThat(pdf.outline()).as("bookmarks").anyMatch(title -> title.contains(section.heading()));
        }
        soft.assertThat(pdf.title()).as("metadata title").isEqualTo(ReportText.documentTitle(report));
        soft.assertThat(pdf.author()).as("metadata author").isEqualTo(ReportText.AUTHOR);
        soft.assertThat(pdf.language()).as("document language").startsWith("en");
    }

    /** The first page, from {@code from} on, whose text contains {@code text}; -1 when there is none. */
    private static int firstPageWith(PdfFacts pdf, String text, int from) {
        for (int i = from; i < pdf.pageCount(); i++) {
            if (pdf.pageTexts().get(i).contains(text)) {
                return i;
            }
        }
        return -1;
    }

    private static Offset<Double> within() {
        return Offset.offset(TOLERANCE);
    }
}
