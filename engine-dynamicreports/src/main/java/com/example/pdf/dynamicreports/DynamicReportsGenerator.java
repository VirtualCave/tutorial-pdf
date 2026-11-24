package com.example.pdf.dynamicreports;

import static net.sf.dynamicreports.report.builder.DynamicReports.cmp;
import static net.sf.dynamicreports.report.builder.DynamicReports.col;
import static net.sf.dynamicreports.report.builder.DynamicReports.concatenatedReport;
import static net.sf.dynamicreports.report.builder.DynamicReports.export;
import static net.sf.dynamicreports.report.builder.DynamicReports.field;
import static net.sf.dynamicreports.report.builder.DynamicReports.grp;
import static net.sf.dynamicreports.report.builder.DynamicReports.hyperLink;
import static net.sf.dynamicreports.report.builder.DynamicReports.margin;
import static net.sf.dynamicreports.report.builder.DynamicReports.report;
import static net.sf.dynamicreports.report.builder.DynamicReports.sbt;
import static net.sf.dynamicreports.report.builder.DynamicReports.stl;
import static net.sf.dynamicreports.report.builder.DynamicReports.type;

import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.example.pdf.model.ChartRenderer;
import com.example.pdf.model.Formats;
import com.example.pdf.model.Kpi;
import com.example.pdf.model.PdfGenerator;
import com.example.pdf.model.ProductMonthRow;
import com.example.pdf.model.RegionSales;
import com.example.pdf.model.ReportAssets;
import com.example.pdf.model.ReportAssets.Decoration;
import com.example.pdf.model.ReportText;
import com.example.pdf.model.SaleLine;
import com.example.pdf.model.SalesReport;
import com.example.pdf.model.Section;

import net.sf.dynamicreports.jasper.builder.JasperReportBuilder;
import net.sf.dynamicreports.jasper.builder.export.JasperPdfExporterBuilder;
import net.sf.dynamicreports.report.base.expression.AbstractSimpleExpression;
import net.sf.dynamicreports.report.base.expression.AbstractValueFormatter;
import net.sf.dynamicreports.report.builder.DynamicReports;
import net.sf.dynamicreports.report.builder.FieldBuilder;
import net.sf.dynamicreports.report.builder.HyperLinkBuilder;
import net.sf.dynamicreports.report.builder.VariableBuilder;
import net.sf.dynamicreports.report.builder.column.TextColumnBuilder;
import net.sf.dynamicreports.report.builder.component.ComponentBuilder;
import net.sf.dynamicreports.report.builder.component.HorizontalListBuilder;
import net.sf.dynamicreports.report.builder.component.TextFieldBuilder;
import net.sf.dynamicreports.report.builder.group.CustomGroupBuilder;
import net.sf.dynamicreports.report.builder.style.FontBuilder;
import net.sf.dynamicreports.report.builder.style.StyleBuilder;
import net.sf.dynamicreports.report.constant.Calculation;
import net.sf.dynamicreports.report.constant.Evaluation;
import net.sf.dynamicreports.report.constant.GroupHeaderLayout;
import net.sf.dynamicreports.report.constant.HorizontalTextAlignment;
import net.sf.dynamicreports.report.constant.HyperLinkType;
import net.sf.dynamicreports.report.constant.LineSpacing;
import net.sf.dynamicreports.report.constant.LineStyle;
import net.sf.dynamicreports.report.constant.PageOrientation;
import net.sf.dynamicreports.report.constant.TextAdjust;
import net.sf.dynamicreports.report.constant.WhenNoDataType;
import net.sf.dynamicreports.report.definition.ReportParameters;
import net.sf.dynamicreports.report.exception.DRException;
import net.sf.jasperreports.engine.data.JRMapCollectionDataSource;

/**
 * The report built with the fluent Java API of DynamicReports, which generates JasperReports designs at run time:
 * no template files, columns and subtotals declared in code.
 *
 * <p>The sections are separate reports concatenated into one PDF, because a JasperReports 6 report has a single
 * page orientation. DynamicReports continues the page numbers from one report to the next, but nothing knows the
 * total or where each section starts until every section is filled: the generator fills them twice.
 */
public final class DynamicReportsGenerator implements PdfGenerator {

    private static final Color PINE = new Color(0x123B2A);
    private static final Color CRIMSON = new Color(0xC62828);
    private static final Color GREY_TEXT = new Color(0x5F6B63);
    private static final Color GREY_LINE = new Color(0x8F9A92);
    private static final Color RULE = new Color(0xDCE3DD);
    private static final Color SHADE = new Color(0xF3F6F1);
    private static final Color GROUP = new Color(0xE1EADF);
    private static final Color GOLD = new Color(0xD4A017);
    private static final Color PINK = new Color(0xFBECEC);
    private static final Color PINK_SHADE = new Color(0xF4D9D9);
    private static final Color GREEN = new Color(0x1B7F4C);
    private static final Color RED = new Color(0xB3261E);

    private static final int PAGE_WIDTH = 595;
    private static final int PAGE_HEIGHT = 842;
    private static final int SIDE = 51;
    private static final int TOP = 62;
    private static final int BOTTOM = 57;
    private static final int WIDTH = 493;
    private static final int WIDE = 740;

    /**
     * The font of every element without its own style, such as subtotal labels. Without it DynamicReports picks
     * its default font, which the PDF exporter replaces with a Helvetica that PDF/A rejects for not being embedded.
     */
    private static final FontBuilder DEFAULT_FONT = stl.font(ReportAssets.FONT_FAMILY, false, false, 10);

    // Font sizes are integers in DynamicReports: the 9.5 pt body and 7.5 pt margins of the design become 10 and 8
    private static final StyleBuilder BASE = stl.style().setFontName(ReportAssets.FONT_FAMILY).setFontSize(10)
            .setForegroundColor(PINE);
    private static final StyleBuilder BODY = stl.style(BASE).setHorizontalTextAlignment(HorizontalTextAlignment.JUSTIFIED)
            .setLineSpacing(LineSpacing.FIXED).setLineSpacingSize(13.8f);
    private static final StyleBuilder H2 = stl.style(BASE).setFontSize(17).setBold(true);
    private static final StyleBuilder MARGIN_TEXT = stl.style(BASE).setFontSize(8).setForegroundColor(GREY_TEXT);
    private static final StyleBuilder HEADER_CELL = stl.style(BASE).setFontSize(8).setBold(true)
            .setForegroundColor(Color.WHITE).setBackgroundColor(PINE).setPadding(stl.padding().setTop(4).setBottom(4)
                    .setLeft(4).setRight(4));
    private static final StyleBuilder CELL = stl.style(BASE).setFontSize(8)
            .setPadding(stl.padding().setTop(3).setBottom(3).setLeft(4).setRight(4))
            .setBottomBorder(stl.pen(0.3f, LineStyle.SOLID).setLineColor(RULE));
    private static final StyleBuilder TOTAL = stl.style(BASE).setFontSize(8).setBold(true)
            .setForegroundColor(Color.WHITE).setBackgroundColor(CRIMSON)
            .setPadding(stl.padding().setTop(3).setBottom(3).setLeft(4).setRight(4));

    @Override
    public String name() {
        return "dynamicreports";
    }

    @Override
    public void generate(SalesReport report, OutputStream out) throws DRException {
        // First pass: fill every section on its own to learn how many pages it takes
        List<Integer> pages = new ArrayList<>();
        for (JasperReportBuilder section : sections(report, PageNumbers.UNKNOWN)) {
            pages.add(section.toJasperPrint().getPages().size());
        }
        // Second pass: the same sections with the real page numbers, concatenated into one PDF
        concatenatedReport()
                .continuousPageNumbering()
                .concatenate(sections(report, PageNumbers.of(pages)).toArray(JasperReportBuilder[]::new))
                .toPdf(exporter(report, out));
    }

    private static JasperPdfExporterBuilder exporter(SalesReport report, OutputStream out) {
        return export.pdfExporter(out)
                .setMetadataTitle(ReportText.documentTitle(report))
                .setMetadataAuthor(ReportText.AUTHOR)
                .setMetadataSubject(ReportText.TITLE + " - " + ReportText.SUBTITLE)
                .setMetadataKeyWords(ReportText.KEYWORDS)
                // JasperReports 6 still writes tagged PDF. Its PDF/A option (PDF/A-1 only) is left off: the file
                // declares PDF/A-1A, but veraPDF finds the XMP metadata written by its old OpenPDF invalid
                // (pdf:keywords in lower case, titles without a default language) and links without the print flag
                .setTagged(true)
                .setTagLanguage(ReportText.LANGUAGE);
    }

    /**
     * Where each section starts and how many pages the document has, once a first fill has counted them.
     *
     * @param first the first page of each section, in the order of {@link #sections}
     */
    private record PageNumbers(List<Integer> first, int total) {

        /** The first pass: every section starts at page 1 and the total is not known yet. */
        static final PageNumbers UNKNOWN = new PageNumbers(List.of(1, 1, 1, 1, 1, 1, 1), 0);

        static PageNumbers of(List<Integer> pages) {
            List<Integer> first = new ArrayList<>();
            int next = 1;
            for (int count : pages) {
                first.add(next);
                next += count;
            }
            return new PageNumbers(first, next - 1);
        }

        int first(Section section) {
            // The cover and the contents come before the numbered sections
            return first.get(section.ordinal() + 2);
        }
    }

    private static List<JasperReportBuilder> sections(SalesReport report, PageNumbers numbers) {
        return List.of(cover(report), contents(report, numbers), summary(report, numbers), regions(report, numbers),
                detail(report, numbers), matrix(report, numbers), notes(report, numbers));
    }

    // ------------------------------------------------------------------ sections

    private static JasperReportBuilder cover(SalesReport report) {
        StyleBuilder company = stl.style(BASE).setFontSize(13).setBold(true).setForegroundColor(Color.WHITE);
        return report()
                .setDefaultFont(DEFAULT_FONT)
                .setPageFormat(PAGE_WIDTH, PAGE_HEIGHT, PageOrientation.PORTRAIT)
                .setPageMargin(margin(0))
                .setWhenNoDataType(WhenNoDataType.ALL_SECTIONS_NO_DETAIL)
                // The background band is printed under the title band: the band image behind the logo and the
                // company name, the scene on the bottom edge of the page (700 + 142 = 842 pt)
                .background(cmp.verticalList(
                        decoration(Decoration.BAND),
                        cmp.verticalGap(PAGE_HEIGHT - mm(Decoration.BAND.heightMm()) - mm(Decoration.SCENE.heightMm())),
                        decoration(Decoration.SCENE)))
                .title(
                        // A trailing gap rather than a fixed height: a fixed-height list spreads the spare space
                        // between its components and pushes the company name to the bottom of the band
                        cmp.verticalList(
                                cmp.verticalGap(85),
                                indented(cmp.image(new ByteArrayInputStream(ReportAssets.logoPng())).setFixedDimension(85, 85)),
                                cmp.verticalGap(23),
                                indented(cmp.text(ReportText.COMPANY).setStyle(company).setFixedHeight(19)),
                                cmp.verticalGap(171)
                        ),
                        decoration(Decoration.GARLAND),
                        cmp.verticalGap(mm(6)),
                        indented(cmp.text(ReportText.TITLE).setStyle(stl.style(BASE).setFontSize(34).setBold(true)).setFixedHeight(47)),
                        cmp.verticalGap(7),
                        indented(cmp.text(report.quarter() + " · " + ReportText.SUBTITLE)
                                .setStyle(stl.style(BASE).setFontSize(15).setForegroundColor(CRIMSON)).setFixedHeight(22)),
                        cmp.verticalGap(29),
                        indented(cmp.rectangle().setStyle(stl.style().setBackgroundColor(GOLD)
                                .setLinePen(stl.pen(0f, LineStyle.SOLID))).setFixedDimension(113, 4)),
                        cmp.verticalGap(23),
                        indented(cmp.text(ReportText.PREPARED_BY).setStyle(stl.style(MARGIN_TEXT).setFontSize(10)).setFixedHeight(15)),
                        cmp.verticalGap(4),
                        indented(cmp.text(ReportText.CONFIDENTIAL).setStyle(stl.style(MARGIN_TEXT).setFontSize(10)).setFixedHeight(15)),
                        cmp.verticalGap(mm(8)),
                        indented(cmp.text(ReportText.GREETING)
                                .setStyle(stl.style(BASE).setFontSize(16).setBold(true).setForegroundColor(CRIMSON))
                                .setFixedHeight(23)));
    }

    /** The contents page, written with the start pages the first pass counted. */
    private static JasperReportBuilder contents(SalesReport report, PageNumbers numbers) {
        StyleBuilder line = stl.style(BASE).setFontSize(11).setTopPadding(7);
        StyleBuilder number = stl.style(line).setBold(true).setForegroundColor(CRIMSON)
                .setHorizontalTextAlignment(HorizontalTextAlignment.RIGHT);
        List<ComponentBuilder<?, ?>> title = new ArrayList<>(List.of(cmp.verticalGap(TOP), heading(ReportText.CONTENTS, false)));
        for (Section section : Section.values()) {
            title.add(cmp.horizontalList(
                    cmp.text(section.heading()).setStyle(line).setHyperLink(linkTo(section)),
                    cmp.text(String.valueOf(numbers.first(section))).setStyle(number).setFixedWidth(73)
                            .setHyperLink(linkTo(section))
            ).setStyle(stl.style().setBottomBorder(stl.pen(0.5f, LineStyle.DOTTED).setLineColor(GREY_LINE))).setFixedHeight(30));
        }
        // The contents are the second report of the book: page 2 in the second pass, page 1 when filled alone
        return page(report, numbers, numbers.first().get(1), false)
                .setWhenNoDataType(WhenNoDataType.ALL_SECTIONS_NO_DETAIL)
                .title(title.toArray(ComponentBuilder[]::new));
    }

    /** Setting the anchor is not enough: without the type, the PDF gets no link. */
    private static HyperLinkBuilder linkTo(Section section) {
        return hyperLink().setAnchor(section.heading()).setType(HyperLinkType.LOCAL_ANCHOR);
    }

    private static JasperReportBuilder summary(SalesReport report, PageNumbers numbers) {
        List<ComponentBuilder<?, ?>> cards = new ArrayList<>();
        for (Kpi kpi : report.kpis()) {
            if (!cards.isEmpty()) {
                cards.add(cmp.horizontalGap(7));
            }
            // Square corners: a JasperReports frame has no border radius
            cards.add(cmp.verticalList(
                    cmp.text(kpi.label()).setStyle(stl.style(BASE).setFontSize(8).setForegroundColor(GREY_TEXT)).setFixedHeight(12),
                    cmp.text(kpi.value()).setStyle(stl.style(BASE).setFontSize(13).setBold(true)).setFixedHeight(19),
                    cmp.text(kpi.change()).setStyle(stl.style(BASE).setFontSize(9).setBold(true)
                            .setForegroundColor(kpi.positive() ? GREEN : RED)).setFixedHeight(13)
            ).setStyle(stl.style().setBackgroundColor(SHADE).setTopBorder(stl.pen(3.4f, LineStyle.SOLID).setLineColor(CRIMSON))
                    .setPadding(stl.padding().setTop(10).setBottom(10).setLeft(11).setRight(4))).setFixedWidth(118));
        }
        ComponentBuilder<?, ?> insight = cmp.verticalList(
                cmp.text(ReportText.INSIGHT_TITLE).setStyle(stl.style(BASE).setBold(true).setForegroundColor(CRIMSON)).setFixedHeight(14),
                cmp.verticalGap(3),
                cmp.text(report.insight()).setStyle(BODY).setTextAdjust(TextAdjust.STRETCH_HEIGHT)
        ).setStyle(stl.style().setBackgroundColor(PINK).setLeftBorder(stl.pen(4.25f, LineStyle.SOLID).setLineColor(CRIMSON))
                .setPadding(stl.padding().setTop(11).setBottom(11).setLeft(16).setRight(16)));

        return page(report, numbers, numbers.first(Section.SUMMARY), false)
                .setWhenNoDataType(WhenNoDataType.ALL_SECTIONS_NO_DETAIL)
                .title(cmp.verticalGap(TOP), heading(Section.SUMMARY.heading(), true),
                        paragraph(report.summary().get(0)), paragraph(report.summary().get(1)),
                        cmp.horizontalList(cards.toArray(ComponentBuilder[]::new)), cmp.verticalGap(14), insight);
    }

    private static JasperReportBuilder regions(SalesReport report, PageNumbers numbers) {
        List<String> titles = ReportText.REGION_COLUMNS;
        TextColumnBuilder<String> region = col.column(titles.get(0), "region", type.stringType()).setFixedWidth(138);
        TextColumnBuilder<Integer> invoices = right(col.column(titles.get(1), "invoices", type.integerType()), 79)
                .setValueFormatter(new NumberFormatter());
        TextColumnBuilder<Integer> units = right(col.column(titles.get(2), "units", type.integerType()), 79)
                .setValueFormatter(new NumberFormatter());
        TextColumnBuilder<BigDecimal> revenue = right(col.column(titles.get(3), "revenue", type.bigDecimalType()), 108)
                .setValueFormatter(new MoneyFormatter());
        TextColumnBuilder<String> share = right(col.column(titles.get(4), "share", type.stringType()), 89);

        List<Map<String, ?>> rows = new ArrayList<>();
        List<RegionSales> list = report.regions();
        for (int i = 0; i < list.size(); i++) {
            RegionSales r = list.get(i);
            rows.add(Map.of("region", r.region(), "invoices", r.lines().size(), "units", r.units(),
                    "revenue", r.subtotal(), "share", Formats.share(r.subtotal(), report.grandTotal()), "shade", i % 2 == 1));
        }
        int chartHeight = WIDTH * ChartRenderer.HEIGHT / ChartRenderer.WIDTH;
        return table(report, numbers, numbers.first(Section.REGIONS), false)
                .columns(region, invoices, units, revenue, share)
                // The grand total row: DynamicReports adds up the columns itself
                .subtotalsAtSummary(sbt.text(ReportText.GRAND_TOTAL, region).setStyle(TOTAL),
                        sbt.sum(invoices).setValueFormatter(new NumberFormatter()),
                        sbt.sum(units).setValueFormatter(new NumberFormatter()),
                        sbt.sum(revenue).setValueFormatter(new MoneyFormatter()),
                        sbt.text(Formats.share(report.grandTotal(), report.grandTotal()), share))
                .setSubtotalStyle(stl.style(TOTAL).setHorizontalTextAlignment(HorizontalTextAlignment.RIGHT))
                .title(cmp.verticalGap(TOP), heading(Section.REGIONS.heading(), true), paragraph(ReportText.REGIONS_INTRO),
                        cmp.verticalGap(11),
                        cmp.image(new ByteArrayInputStream(report.chartPng())).setFixedDimension(WIDTH, chartHeight),
                        cmp.text(ReportText.CHART_CAPTION).setStyle(stl.style(BASE).setFontSize(8).setItalic(true)
                                .setForegroundColor(GREY_TEXT).setHorizontalTextAlignment(HorizontalTextAlignment.CENTER))
                                .setFixedHeight(12),
                        cmp.verticalGap(25))
                .setDataSource(new JRMapCollectionDataSource(rows));
    }

    private static JasperReportBuilder detail(SalesReport report, PageNumbers numbers) {
        List<String> titles = ReportText.DETAIL_COLUMNS;
        TextColumnBuilder<String> invoice = col.column(titles.get(0), "invoice", type.stringType()).setFixedWidth(62);
        TextColumnBuilder<String> date = col.column(titles.get(1), "date", type.stringType()).setFixedWidth(57);
        TextColumnBuilder<String> customer = col.column(titles.get(2), "customer", type.stringType()).setFixedWidth(99);
        TextColumnBuilder<String> product = col.column(titles.get(3), "product", type.stringType()).setFixedWidth(126);
        TextColumnBuilder<Integer> units = right(col.column(titles.get(4), "units", type.integerType()), 34);
        TextColumnBuilder<BigDecimal> unitPrice = right(col.column(titles.get(5), "unitPrice", type.bigDecimalType()), 49)
                .setValueFormatter(new MoneyFormatter());
        TextColumnBuilder<BigDecimal> amount = right(col.column(titles.get(6), "amount", type.bigDecimalType()), 66)
                .setValueFormatter(new MoneyFormatter());

        CustomGroupBuilder region = grp.group(field("regionHeader", String.class))
                .setHeaderLayout(GroupHeaderLayout.VALUE)
                .setStyle(stl.style(BASE).setFontSize(8).setBold(true).setBackgroundColor(GROUP)
                        .setPadding(stl.padding().setTop(4).setBottom(4).setLeft(4).setRight(4)))
                .setPadding(0)
                .setMinHeightToStartNewPage(60);

        List<Map<String, ?>> rows = new ArrayList<>();
        for (RegionSales r : report.regions()) {
            List<SaleLine> lines = r.lines();
            for (int i = 0; i < lines.size(); i++) {
                SaleLine line = lines.get(i);
                Map<String, Object> row = new HashMap<>();
                row.put("regionHeader", ReportText.regionHeader(r));
                row.put("subtotalLabel", ReportText.subtotal(r.region()));
                row.put("invoice", line.invoice());
                row.put("date", Formats.date(line.date()));
                row.put("customer", line.customer());
                row.put("product", line.product());
                row.put("units", line.units());
                row.put("unitPrice", line.unitPrice());
                row.put("amount", line.amount());
                row.put("shade", i % 2 == 1);
                rows.add(row);
            }
        }
        // Sums computed by JasperReports variables. The subtotal helpers (sbt) would compute them too, but they put
        // a label inside the value's own column: here the label spans the first four columns, as in the design
        VariableBuilder<Integer> groupUnits = DynamicReports.<Integer>variable(units, Calculation.SUM)
                .setResetType(Evaluation.GROUP).setResetGroup(region);
        VariableBuilder<BigDecimal> groupAmount = DynamicReports.<BigDecimal>variable(amount, Calculation.SUM)
                .setResetType(Evaluation.GROUP).setResetGroup(region);
        VariableBuilder<Integer> totalUnits = DynamicReports.variable(units, Calculation.SUM);
        VariableBuilder<BigDecimal> totalAmount = DynamicReports.variable(amount, Calculation.SUM);
        // At a group footer an expression reading a field already sees the first record of the next group, so the
        // label of each subtotal would name the next region: a variable keeps the first value of its own group
        FieldBuilder<String> subtotalLabel = field("subtotalLabel", String.class);
        VariableBuilder<String> groupLabel = DynamicReports.<String>variable(subtotalLabel, Calculation.FIRST)
                .setResetType(Evaluation.GROUP).setResetGroup(region);
        StyleBuilder subtotal = stl.style(BASE).setFontSize(8).setBold(true)
                .setPadding(stl.padding().setTop(3).setBottom(8).setLeft(4).setRight(4));
        region.footer(totalRow(cmp.text(groupLabel), groupUnits, groupAmount, subtotal)
                .setStyle(stl.style().setTopBorder(stl.pen(0.8f, LineStyle.SOLID).setLineColor(PINE))));

        return table(report, numbers, numbers.first(Section.DETAIL), false)
                .columns(invoice, date, customer, product, units, unitPrice, amount)
                .groupBy(region)
                .fields(subtotalLabel)
                .variables(groupLabel, groupUnits, groupAmount, totalUnits, totalAmount)
                .summary(totalRow(cmp.text(ReportText.GRAND_TOTAL), totalUnits, totalAmount, TOTAL)
                        .setStyle(stl.style().setBackgroundColor(CRIMSON)))
                .title(cmp.verticalGap(TOP), heading(Section.DETAIL.heading(), true), paragraph(ReportText.DETAIL_INTRO))
                .setDataSource(new JRMapCollectionDataSource(rows));
    }

    /** A subtotal or total row of the detail table: label over the first four columns, units and amount. */
    private static HorizontalListBuilder totalRow(TextFieldBuilder<String> label, VariableBuilder<Integer> units,
                                                  VariableBuilder<BigDecimal> amount, StyleBuilder style) {
        StyleBuilder number = stl.style(style).setHorizontalTextAlignment(HorizontalTextAlignment.RIGHT);
        return cmp.horizontalList(
                label.setStyle(style).setFixedWidth(344),
                cmp.text(units).setValueFormatter(new NumberFormatter()).setStyle(number).setFixedWidth(34),
                cmp.text("").setStyle(style).setFixedWidth(49),
                cmp.text(amount).setValueFormatter(new MoneyFormatter()).setStyle(number).setFixedWidth(66));
    }

    private static JasperReportBuilder matrix(SalesReport report, PageNumbers numbers) {
        StyleBuilder cell = stl.style(CELL).setFontSize(7).setPadding(stl.padding().setTop(3).setBottom(3).setLeft(3).setRight(3));
        StyleBuilder quarter = stl.style(cell).setBackgroundColor(PINK)
                .conditionalStyles(stl.conditionalStyle(new Shaded()).setBackgroundColor(PINK_SHADE));
        TextColumnBuilder<String> product = col.column(ReportText.MATRIX_PRODUCT_COLUMN, "product", type.stringType())
                .setFixedWidth(155).setStyle(cell);
        List<TextColumnBuilder<BigDecimal>> months = new ArrayList<>();
        for (int m = 0; m < report.months().size(); m++) {
            TextColumnBuilder<BigDecimal> month = right(col.column(report.months().get(m), "m" + m, type.bigDecimalType()), 45)
                    .setValueFormatter(new WholeMoneyFormatter());
            months.add(m >= 9 ? month.setStyle(stl.style(quarter).setHorizontalTextAlignment(HorizontalTextAlignment.RIGHT))
                    : month.setStyle(stl.style(cell).setHorizontalTextAlignment(HorizontalTextAlignment.RIGHT)));
        }
        TextColumnBuilder<BigDecimal> total = right(col.column(ReportText.TOTAL_COLUMN, "total", type.bigDecimalType()), 45)
                .setValueFormatter(new WholeMoneyFormatter())
                .setStyle(stl.style(cell).setBold(true).setHorizontalTextAlignment(HorizontalTextAlignment.RIGHT));

        List<Map<String, ?>> rows = new ArrayList<>();
        List<ProductMonthRow> matrix = report.matrix();
        for (int r = 0; r < matrix.size(); r++) {
            ProductMonthRow row = matrix.get(r);
            Map<String, Object> values = new HashMap<>();
            values.put("product", row.product());
            for (int m = 0; m < row.amounts().size(); m++) {
                values.put("m" + m, row.amounts().get(m));
            }
            values.put("total", row.total());
            values.put("shade", r % 2 == 1);
            rows.add(values);
        }
        List<TextColumnBuilder<?>> columns = new ArrayList<>();
        columns.add(product);
        columns.addAll(months);
        columns.add(total);
        StyleBuilder header = stl.style(HEADER_CELL).setFontSize(7)
                .setPadding(stl.padding().setTop(4).setBottom(4).setLeft(3).setRight(3));
        StyleBuilder totalStyle = stl.style(TOTAL).setFontSize(7).setHorizontalTextAlignment(HorizontalTextAlignment.RIGHT)
                .setPadding(stl.padding().setTop(3).setBottom(3).setLeft(3).setRight(3));
        product.setTitleStyle(stl.style(header).setHorizontalTextAlignment(HorizontalTextAlignment.LEFT));
        List<net.sf.dynamicreports.report.builder.subtotal.SubtotalBuilder<?, ?>> totals = new ArrayList<>();
        totals.add(sbt.text(ReportText.TOTAL_COLUMN, product)
                .setStyle(stl.style(totalStyle).setHorizontalTextAlignment(HorizontalTextAlignment.LEFT)));
        months.forEach(month -> totals.add(sbt.sum(month).setValueFormatter(new WholeMoneyFormatter())));
        totals.add(sbt.sum(total).setValueFormatter(new WholeMoneyFormatter()));
        return table(report, numbers, numbers.first(Section.MATRIX), true)
                .setColumnTitleStyle(stl.style(header).setHorizontalTextAlignment(HorizontalTextAlignment.RIGHT))
                .columns(columns.toArray(TextColumnBuilder[]::new))
                .subtotalsAtSummary(totals.toArray(net.sf.dynamicreports.report.builder.subtotal.SubtotalBuilder[]::new))
                .setSubtotalStyle(totalStyle)
                .title(cmp.verticalGap(TOP), heading(Section.MATRIX.heading(), true), paragraph(ReportText.MATRIX_INTRO))
                .setDataSource(new JRMapCollectionDataSource(rows));
    }

    private static JasperReportBuilder notes(SalesReport report, PageNumbers numbers) {
        List<ComponentBuilder<?, ?>> title = new ArrayList<>(List.of(cmp.verticalGap(TOP),
                heading(Section.NOTES.heading(), true), paragraph(ReportText.NOTES.get(0))));
        for (String bullet : ReportText.NOTE_BULLETS) {
            title.add(cmp.horizontalList(
                    cmp.horizontalGap(7),
                    cmp.text("•").setStyle(BASE).setFixedWidth(10),
                    cmp.text(bullet).setStyle(BODY).setTextAdjust(TextAdjust.STRETCH_HEIGHT)));
            title.add(cmp.verticalGap(4));
        }
        title.add(cmp.verticalGap(4));
        title.add(paragraph(ReportText.NOTES.get(1)));
        title.add(cmp.text(ReportText.DASHBOARD_TEXT).setStyle(stl.style(BASE).setForegroundColor(CRIMSON))
                .setHyperLink(hyperLink(ReportText.DASHBOARD_URL)).setFixedHeight(14));
        title.add(cmp.verticalGap(mm(ReportAssets.TREE_GAP_MM)));
        // Centred with a computed gap: a filler on each side does not centre an image of fixed width
        int treeIndent = (WIDTH - mm(Decoration.TREE.widthMm())) / 2;
        title.add(cmp.horizontalList(cmp.horizontalGap(treeIndent), decoration(Decoration.TREE)));
        return page(report, numbers, numbers.first(Section.NOTES), false)
                .setWhenNoDataType(WhenNoDataType.ALL_SECTIONS_NO_DETAIL)
                .title(title.toArray(ComponentBuilder[]::new));
    }

    // ------------------------------------------------------------------ building blocks

    /**
     * A page with the header and footer texts. Both live in the background band, printed on every page at fixed
     * positions; the page header band is only a spacer from the second page on, because on the first page
     * JasperReports prints the title band before the page header.
     */
    private static JasperReportBuilder page(SalesReport report, PageNumbers numbers, int firstPage, boolean landscape) {
        int width = landscape ? WIDE : WIDTH;
        int height = landscape ? PAGE_WIDTH : PAGE_HEIGHT;
        StyleBuilder right = stl.style(MARGIN_TEXT).setHorizontalTextAlignment(HorizontalTextAlignment.RIGHT);
        return report()
                .setDefaultFont(DEFAULT_FONT)
                // Always the portrait size: the landscape orientation swaps width and height itself
                .setPageFormat(PAGE_WIDTH, PAGE_HEIGHT, landscape ? PageOrientation.LANDSCAPE : PageOrientation.PORTRAIT)
                .setPageMargin(margin().setLeft(SIDE).setRight(SIDE).setTop(0).setBottom(0))
                .background(cmp.verticalList(
                        cmp.verticalGap(40),
                        cmp.horizontalList(cmp.text(ReportText.header()).setStyle(MARGIN_TEXT),
                                cmp.text(report.quarter()).setStyle(right).setFixedWidth(100)).setFixedHeight(11),
                        cmp.verticalGap(height - 40 - 11 - 46),
                        cmp.horizontalList(cmp.text(ReportText.CONFIDENTIAL).setStyle(MARGIN_TEXT),
                                cmp.text(new PageOf(numbers.total())).setStyle(stl.style(right).setForegroundColor(PINE))
                                        .setFixedWidth(200)).setFixedHeight(11)
                ).setFixedWidth(width))
                .pageHeader(cmp.verticalGap(TOP))
                .setPageHeaderPrintWhenExpression(new AfterPage(firstPage))
                .pageFooter(cmp.verticalGap(BOTTOM));
    }

    /** A page with a table: column titles repeated on every page and shaded rows. */
    private static JasperReportBuilder table(SalesReport report, PageNumbers numbers, int firstPage, boolean landscape) {
        return page(report, numbers, firstPage, landscape)
                .setColumnTitleStyle(HEADER_CELL)
                .setColumnStyle(CELL)
                .fields(field("shade", Boolean.class))
                .detailRowHighlighters(stl.conditionalStyle(new Shaded()).setBackgroundColor(SHADE));
    }

    private static <T> TextColumnBuilder<T> right(TextColumnBuilder<T> column, int width) {
        return column.setFixedWidth(width).setHorizontalTextAlignment(HorizontalTextAlignment.RIGHT)
                .setTitleStyle(stl.style(HEADER_CELL).setHorizontalTextAlignment(HorizontalTextAlignment.RIGHT));
    }

    /** An h2: anchor and bookmark level give both the outline entry and the target of the contents links. */
    private static ComponentBuilder<?, ?> heading(String text, boolean bookmark) {
        var title = cmp.text(text).setStyle(H2).setFixedHeight(25);
        if (bookmark) {
            title.setAnchorName(text).setBookmarkLevel(1);
        }
        // The holly stands on the rule: the row is 30 pt high (10 pt gap + 20 pt holly), the title 25 pt
        return cmp.verticalList(
                cmp.horizontalList(title, cmp.verticalList(cmp.verticalGap(10), decoration(Decoration.HOLLY))
                        .setFixedWidth(mm(Decoration.HOLLY.widthMm()))),
                cmp.line().setPen(stl.pen(0.8f, LineStyle.SOLID).setLineColor(CRIMSON)).setFixedHeight(1),
                cmp.verticalGap(10));
    }

    private static ComponentBuilder<?, ?> paragraph(String text) {
        return cmp.verticalList(cmp.text(text).setStyle(BODY).setTextAdjust(TextAdjust.STRETCH_HEIGHT), cmp.verticalGap(8));
    }

    /** A millimetre in points, rounded: DynamicReports sizes are integers. */
    private static int mm(double millimetres) {
        return (int) Math.round(millimetres * 72 / 25.4);
    }

    /**
     * A decoration image at its design size. The PNGs are opaque, so PDF/A is not affected. JasperReports tags
     * the document and gives its images no alternative text.
     */
    private static ComponentBuilder<?, ?> decoration(Decoration decoration) {
        return cmp.image(new ByteArrayInputStream(decoration.png()))
                .setFixedDimension(mm(decoration.widthMm()), mm(decoration.heightMm()));
    }

    private static ComponentBuilder<?, ?> indented(ComponentBuilder<?, ?> component) {
        return cmp.horizontalList(cmp.horizontalGap(57), component, cmp.filler());
    }

    // ------------------------------------------------------------------ expressions and formatters

    /** Expressions are Java objects evaluated while filling: no expression language, no compilation of strings. */
    private static final class PageOf extends AbstractSimpleExpression<String> {

        private final int total;

        PageOf(int total) {
            this.total = total;
        }

        @Override
        public String evaluate(ReportParameters parameters) {
            return ReportText.pageOf(parameters.getPageNumber(), total);
        }
    }

    private static final class AfterPage extends AbstractSimpleExpression<Boolean> {

        private final int page;

        AfterPage(int page) {
            this.page = page;
        }

        @Override
        public Boolean evaluate(ReportParameters parameters) {
            return parameters.getPageNumber() > page;
        }
    }

    private static final class Shaded extends AbstractSimpleExpression<Boolean> {

        @Override
        public Boolean evaluate(ReportParameters parameters) {
            return parameters.getValue("shade");
        }
    }

    private static final class MoneyFormatter extends AbstractValueFormatter<String, BigDecimal> {

        @Override
        public String format(BigDecimal value, ReportParameters parameters) {
            return Formats.money(value);
        }
    }

    private static final class WholeMoneyFormatter extends AbstractValueFormatter<String, BigDecimal> {

        @Override
        public String format(BigDecimal value, ReportParameters parameters) {
            return Formats.wholeMoney(value);
        }
    }

    private static final class NumberFormatter extends AbstractValueFormatter<String, Number> {

        @Override
        public String format(Number value, ReportParameters parameters) {
            return Formats.number(value.longValue());
        }
    }
}
