package com.example.pdf.pdfbox;

import static com.example.pdf.pdfbox.Theme.BODY_LEADING;
import static com.example.pdf.pdfbox.Theme.BODY_SIZE;
import static com.example.pdf.pdfbox.Theme.MARGIN_BOTTOM;
import static com.example.pdf.pdfbox.Theme.MARGIN_TEXT_SIZE;
import static com.example.pdf.pdfbox.Theme.PARAGRAPH_GAP;
import static com.example.pdf.pdfbox.Theme.mm;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDBorderStyleDictionary;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageXYZDestination;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;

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
import com.example.pdf.pdfbox.TableWriter.Cell;
import com.example.pdf.pdfbox.TableWriter.Column;
import com.example.pdf.pdfbox.TableWriter.Row;
import com.example.pdf.pdfbox.TableWriter.Style;

/**
 * The report drawn with the low-level API of PDFBox: every position, line break and page break is computed here.
 *
 * <p>Two passes solve what a layout engine solves for free. The contents page is created empty and filled at the
 * end, when the page of each section is known; the footer "Page X of Y" is added to every page once the total
 * is known.
 */
public final class PdfBoxGenerator implements PdfGenerator {

    private final Fonts.Parsed parsedFonts;

    /** Without OpenType glyph substitution, which the report does not need. Not thread-safe. */
    public PdfBoxGenerator() throws IOException {
        this(false);
    }

    /**
     * @param glyphSubstitution PDFBox's default is {@code true}: see {@link Fonts.Parsed} for what it costs.
     *                          Not thread-safe: the parsed fonts are shared by the documents of one instance.
     */
    public PdfBoxGenerator(boolean glyphSubstitution) throws IOException {
        parsedFonts = new Fonts.Parsed(glyphSubstitution);
    }

    @Override
    public String name() {
        return "pdfbox";
    }

    @Override
    public void generate(SalesReport report, OutputStream out) throws IOException {
        try (PDDocument document = new PDDocument()) {
            document.setVersion(1.7f);
            Fonts fonts = Fonts.load(document, parsedFonts);
            Decorations decorations = new Decorations(document);
            Map<Section, PDPage> sectionPages = new EnumMap<>(Section.class);
            PDPage contentsPage;
            List<PDPage> pages;
            try (Canvas canvas = new Canvas(document, fonts, decorations)) {
                cover(canvas, report);
                contentsPage = canvas.newPage(false);
                summary(canvas, report, sectionPages);
                regions(canvas, report, sectionPages);
                detail(canvas, report, sectionPages);
                matrix(canvas, report, sectionPages);
                notes(canvas, sectionPages);
                pages = List.copyOf(canvas.pages());
            }
            contents(document, fonts, decorations, contentsPage, sectionPages, pages);
            headersAndFooters(document, fonts, decorations, report, pages);
            outline(document, sectionPages);
            document.getDocumentCatalog().setLanguage(ReportText.LANGUAGE);
            PdfAMetadata.apply(document, ReportText.documentTitle(report), ReportText.AUTHOR,
                    ReportText.TITLE + " - " + ReportText.SUBTITLE, ReportText.KEYWORDS);
            document.save(out);
        }
    }

    @Override
    public void close() throws IOException {
        parsedFonts.close();
    }

    // ------------------------------------------------------------------ cover and contents

    private static void cover(Canvas canvas, SalesReport report) throws IOException {
        PDPage page = canvas.newPage(false);
        float pageWidth = page.getMediaBox().getWidth();
        float pageHeight = page.getMediaBox().getHeight();
        Fonts fonts = canvas.fonts;

        // The band is a drawing of snow and stars on pine; the logo and the company name go on top of it
        float bandHeight = mm(Decoration.BAND.heightMm());
        canvas.image(canvas.decorations.get(Decoration.BAND), 0, pageHeight - bandHeight, pageWidth, bandHeight);
        PDImageXObject logo = PDImageXObject.createFromByteArray(canvas.document, ReportAssets.logoPng(), "logo.png");
        canvas.image(logo, mm(20), pageHeight - mm(60), mm(30), mm(30));
        float top = pageHeight - mm(68);
        Paragraphs.draw(canvas, ReportText.COMPANY, fonts.bold(), 13, 13 * 1.45f, Theme.WHITE, mm(20), top, mm(170),
                Paragraphs.Align.LEFT);

        // The garland hangs from the band across the full width of the page
        float garlandHeight = mm(Decoration.GARLAND.heightMm());
        canvas.image(canvas.decorations.get(Decoration.GARLAND), 0, pageHeight - bandHeight - garlandHeight,
                pageWidth, garlandHeight);
        // The winter scene stands on the bottom edge of the page
        canvas.image(canvas.decorations.get(Decoration.SCENE), 0, 0, pageWidth, mm(Decoration.SCENE.heightMm()));

        top = pageHeight - bandHeight - garlandHeight - mm(6);
        top -= Paragraphs.draw(canvas, ReportText.TITLE, fonts.bold(), 34, 34 * 1.15f, Theme.PINE, mm(20), top,
                mm(170), Paragraphs.Align.LEFT) + mm(4);
        top -= Paragraphs.draw(canvas, report.quarter() + " · " + ReportText.SUBTITLE, fonts.regular(), 15,
                15 * 1.45f, Theme.CRIMSON, mm(20), top, mm(170), Paragraphs.Align.LEFT) + mm(10);
        canvas.fill(Theme.GOLD, mm(20), top - mm(1.5), mm(40), mm(1.5));
        top -= mm(1.5) + mm(8);
        for (String meta : List.of(ReportText.PREPARED_BY, ReportText.CONFIDENTIAL)) {
            top -= Paragraphs.draw(canvas, meta, fonts.regular(), 10, 10 * 1.45f, Theme.GREY_TEXT, mm(20), top,
                    mm(170), Paragraphs.Align.LEFT) + mm(1.5);
        }
        top -= mm(8) - mm(1.5);
        Paragraphs.draw(canvas, ReportText.GREETING, fonts.bold(), 16, 16 * 1.45f, Theme.CRIMSON, mm(20), top,
                mm(170), Paragraphs.Align.LEFT);
    }

    /** Second pass: the contents page, now that the page of each section is known. */
    private static void contents(PDDocument document, Fonts fonts, Decorations decorations, PDPage page,
                                 Map<Section, PDPage> sectionPages, List<PDPage> pages) throws IOException {
        try (Canvas canvas = new Canvas(document, fonts, decorations)) {
            canvas.appendTo(page);
            heading(canvas, ReportText.CONTENTS);
            canvas.moveDown(mm(6) - mm(4));
            float leading = 11 * 1.45f;
            float rowHeight = leading + mm(5);
            for (Section section : Section.values()) {
                PDPage target = sectionPages.get(section);
                float top = canvas.y();
                float baseline = top - mm(2.5) - Fonts.baselineOffset(fonts.regular(), 11, leading);
                canvas.text(section.heading(), fonts.regular(), 11, Theme.PINE, canvas.left(), baseline);
                String number = String.valueOf(pages.indexOf(target) + 1);
                canvas.text(number, fonts.bold(), 11, Theme.CRIMSON,
                        canvas.left() + canvas.width() - Fonts.width(fonts.bold(), 11, number), baseline);
                canvas.dottedLine(Theme.GREY_LINE, 0.5f, canvas.left(), top - rowHeight,
                        canvas.left() + canvas.width(), top - rowHeight);
                page.getAnnotations().add(link(new PDRectangle(canvas.left(), top - rowHeight, canvas.width(), rowHeight),
                        target, null));
                canvas.moveDown(rowHeight);
            }
        }
    }

    // ------------------------------------------------------------------ sections

    private static void summary(Canvas canvas, SalesReport report, Map<Section, PDPage> sectionPages) throws IOException {
        startSection(canvas, Section.SUMMARY, false, sectionPages);
        for (String paragraph : report.summary()) {
            paragraph(canvas, paragraph);
        }
        kpiCards(canvas, report.kpis());
        insight(canvas, report.insight());
    }

    /** Four cards with a coloured top border and rounded corners, the CSS table of the template. */
    private static void kpiCards(Canvas canvas, List<Kpi> kpis) throws IOException {
        Fonts fonts = canvas.fonts;
        float gap = mm(2.5);
        float cardWidth = (canvas.width() - gap * (kpis.size() - 1)) / kpis.size();
        float border = mm(1.2);
        float height = border + mm(7) + 8 * 1.45f + 13 * 1.45f + 8.5f * 1.45f;
        canvas.moveDown(mm(3));
        canvas.ensureSpace(height);
        float bottom = canvas.y() - height;
        for (int i = 0; i < kpis.size(); i++) {
            Kpi kpi = kpis.get(i);
            float x = canvas.left() + i * (cardWidth + gap);
            canvas.fillRounded(Theme.SHADE, x, bottom, cardWidth, height, mm(2.5));
            canvas.fillRoundedBorder(Theme.CRIMSON, x, bottom, cardWidth, height, mm(2.5),
                    x, bottom + height - border, cardWidth, border);
            float top = canvas.y() - border - mm(3.5);
            float textX = x + mm(4);
            float textWidth = cardWidth - mm(8);
            top -= Paragraphs.draw(canvas, kpi.label(), fonts.regular(), 8, 8 * 1.45f, Theme.GREY_TEXT, textX, top,
                    textWidth, Paragraphs.Align.LEFT);
            top -= Paragraphs.draw(canvas, kpi.value(), fonts.bold(), 13, 13 * 1.45f, Theme.PINE, textX, top,
                    textWidth, Paragraphs.Align.LEFT);
            Paragraphs.draw(canvas, kpi.change(), fonts.bold(), 8.5f, 8.5f * 1.45f,
                    kpi.positive() ? Theme.GREEN : Theme.RED, textX, top, textWidth, Paragraphs.Align.LEFT);
        }
        canvas.moveDown(height + mm(5));
    }

    private static void insight(Canvas canvas, String insight) throws IOException {
        Fonts fonts = canvas.fonts;
        float border = mm(1.5);
        float textWidth = canvas.width() - border - mm(10);
        float textHeight = Paragraphs.height(insight, fonts.regular(), BODY_SIZE, BODY_LEADING, textWidth);
        float height = mm(4) + BODY_LEADING + mm(1) + textHeight + PARAGRAPH_GAP + mm(1);
        canvas.ensureSpace(height);
        float bottom = canvas.y() - height;
        canvas.fillRounded(Theme.PINK, canvas.left(), bottom, canvas.width(), height, mm(2));
        canvas.fillRoundedBorder(Theme.CRIMSON, canvas.left(), bottom, canvas.width(), height, mm(2),
                canvas.left(), bottom, border, height);
        float x = canvas.left() + border + mm(5);
        float top = canvas.y() - mm(4);
        top -= Paragraphs.draw(canvas, ReportText.INSIGHT_TITLE, fonts.bold(), BODY_SIZE, BODY_LEADING, Theme.CRIMSON,
                x, top, textWidth, Paragraphs.Align.LEFT) + mm(1);
        Paragraphs.draw(canvas, insight, fonts.regular(), BODY_SIZE, BODY_LEADING, Theme.PINE, x, top, textWidth,
                Paragraphs.Align.JUSTIFY);
        canvas.moveDown(height);
    }

    private static void regions(Canvas canvas, SalesReport report, Map<Section, PDPage> sectionPages) throws IOException {
        startSection(canvas, Section.REGIONS, false, sectionPages);
        paragraph(canvas, ReportText.REGIONS_INTRO);

        float width = canvas.width();
        float height = width * ChartRenderer.HEIGHT / ChartRenderer.WIDTH;
        float captionHeight = Paragraphs.height(ReportText.CHART_CAPTION, canvas.fonts.italic(), 8, 8 * 1.45f, width);
        canvas.moveDown(mm(4));
        // The chart and its caption go together: a page break between them would orphan the caption
        canvas.ensureSpace(height + captionHeight);
        PDImageXObject chart = PDImageXObject.createFromByteArray(canvas.document, report.chartPng(), "chart.png");
        canvas.image(chart, canvas.left(), canvas.y() - height, width, height);
        canvas.moveDown(height);
        Paragraphs.draw(canvas, ReportText.CHART_CAPTION, canvas.fonts.italic(), 8, 8 * 1.45f,
                Theme.GREY_TEXT, canvas.left(), canvas.y(), width, Paragraphs.Align.CENTER);
        canvas.moveDown(captionHeight + PARAGRAPH_GAP + mm(6));

        List<Column> columns = List.of(new Column(0.28f, false), new Column(0.16f, true), new Column(0.16f, true),
                new Column(0.22f, true), new Column(0.18f, true));
        TableWriter table = new TableWriter(canvas, columns, Theme.TABLE_SIZE, mm(2),
                TableWriter.row(Style.HEADER, ReportText.REGION_COLUMNS.toArray(String[]::new)));
        table.start();
        List<RegionSales> regions = report.regions();
        for (int i = 0; i < regions.size(); i++) {
            RegionSales r = regions.get(i);
            table.add(TableWriter.row(shade(i), r.region(), Formats.number(r.lines().size()), Formats.number(r.units()),
                    Formats.money(r.subtotal()), Formats.share(r.subtotal(), report.grandTotal())));
        }
        table.add(TableWriter.row(Style.GRAND, ReportText.GRAND_TOTAL, Formats.number(report.lineCount()),
                Formats.number(report.units()), Formats.money(report.grandTotal()),
                Formats.share(report.grandTotal(), report.grandTotal())));
    }

    private static void detail(Canvas canvas, SalesReport report, Map<Section, PDPage> sectionPages) throws IOException {
        startSection(canvas, Section.DETAIL, false, sectionPages);
        paragraph(canvas, ReportText.DETAIL_INTRO);

        // The same shares as the stylesheet: a fixed layout cannot widen a column for a long text as HTML tables do
        List<Column> columns = List.of(new Column(0.125f, false), new Column(0.115f, false), new Column(0.20f, false),
                new Column(0.255f, false), new Column(0.07f, true), new Column(0.10f, true), new Column(0.135f, true));
        TableWriter table = new TableWriter(canvas, columns, Theme.TABLE_SIZE, mm(1.5),
                TableWriter.row(Style.HEADER, ReportText.DETAIL_COLUMNS.toArray(String[]::new)));
        table.start();
        for (RegionSales region : report.regions()) {
            table.add(new Row(Style.GROUP, List.of(Cell.spanning(ReportText.regionHeader(region), 7))));
            List<SaleLine> lines = region.lines();
            for (int i = 0; i < lines.size(); i++) {
                SaleLine line = lines.get(i);
                table.add(TableWriter.row(shade(i), line.invoice(), Formats.date(line.date()), line.customer(),
                        line.product(), String.valueOf(line.units()), Formats.money(line.unitPrice()),
                        Formats.money(line.amount())));
            }
            table.add(new Row(Style.SUBTOTAL, List.of(Cell.spanning(ReportText.subtotal(region.region()), 4),
                    Cell.of(Formats.number(region.units())), Cell.of(""), Cell.of(Formats.money(region.subtotal())))));
        }
        table.add(new Row(Style.GRAND, List.of(Cell.spanning(ReportText.GRAND_TOTAL, 4),
                Cell.of(Formats.number(report.units())), Cell.of(""), Cell.of(Formats.money(report.grandTotal())))));
    }

    private static void matrix(Canvas canvas, SalesReport report, Map<Section, PDPage> sectionPages) throws IOException {
        startSection(canvas, Section.MATRIX, true, sectionPages);
        paragraph(canvas, ReportText.MATRIX_INTRO);

        int months = report.months().size();
        List<Column> columns = new ArrayList<>();
        columns.add(new Column(0.20f, false));
        for (int i = 0; i <= months; i++) {
            columns.add(new Column(0.80f / (months + 1), true));
        }
        List<String> header = new ArrayList<>();
        header.add(ReportText.MATRIX_PRODUCT_COLUMN);
        header.addAll(report.months());
        header.add(ReportText.TOTAL_COLUMN);
        TableWriter table = new TableWriter(canvas, columns, Theme.MATRIX_SIZE, mm(1.2),
                TableWriter.row(Style.HEADER, header.toArray(String[]::new)));
        table.start();
        List<ProductMonthRow> rows = report.matrix();
        for (int r = 0; r < rows.size(); r++) {
            ProductMonthRow row = rows.get(r);
            Style style = shade(r);
            List<Cell> cells = new ArrayList<>();
            cells.add(Cell.of(row.product()));
            for (int m = 0; m < months; m++) {
                boolean quarter = m >= months - 3;
                cells.add(new Cell(Formats.wholeMoney(row.amounts().get(m)), 1,
                        quarter ? (style == Style.SHADE ? Theme.PINK_SHADE : Theme.PINK) : null, false));
            }
            cells.add(new Cell(Formats.wholeMoney(row.total()), 1, null, true));
            table.add(new Row(style, cells));
        }
        List<String> totals = new ArrayList<>();
        totals.add(ReportText.TOTAL_COLUMN);
        report.monthTotals().forEach(total -> totals.add(Formats.wholeMoney(total)));
        totals.add(Formats.wholeMoney(report.matrixTotal()));
        table.add(TableWriter.row(Style.GRAND, totals.toArray(String[]::new)));
    }

    private static void notes(Canvas canvas, Map<Section, PDPage> sectionPages) throws IOException {
        startSection(canvas, Section.NOTES, false, sectionPages);
        paragraph(canvas, ReportText.NOTES.get(0));
        float indent = mm(6);
        for (String bullet : ReportText.NOTE_BULLETS) {
            float height = Paragraphs.height(bullet, canvas.fonts.regular(), BODY_SIZE, BODY_LEADING, canvas.width() - indent);
            canvas.ensureSpace(height);
            float baseline = canvas.y() - Fonts.baselineOffset(canvas.fonts.regular(), BODY_SIZE, BODY_LEADING);
            canvas.text("•", canvas.fonts.regular(), BODY_SIZE, Theme.PINE, canvas.left() + indent - mm(3.5), baseline);
            Paragraphs.draw(canvas, bullet, canvas.fonts.regular(), BODY_SIZE, BODY_LEADING, Theme.PINE,
                    canvas.left() + indent, canvas.y(), canvas.width() - indent, Paragraphs.Align.JUSTIFY);
            canvas.moveDown(height + mm(1.5));
        }
        canvas.moveDown(mm(3) - mm(1.5));
        paragraph(canvas, ReportText.NOTES.get(1));

        float width = Fonts.width(canvas.fonts.regular(), BODY_SIZE, ReportText.DASHBOARD_TEXT);
        canvas.ensureSpace(BODY_LEADING);
        Paragraphs.draw(canvas, ReportText.DASHBOARD_TEXT, canvas.fonts.regular(), BODY_SIZE, BODY_LEADING,
                Theme.CRIMSON, canvas.left(), canvas.y(), canvas.width(), Paragraphs.Align.LEFT);
        canvas.page().getAnnotations().add(link(new PDRectangle(canvas.left(), canvas.y() - BODY_LEADING, width,
                BODY_LEADING), null, ReportText.DASHBOARD_URL));
        canvas.moveDown(BODY_LEADING);

        // A decorated tree closes the notes, centred
        float treeWidth = mm(Decoration.TREE.widthMm());
        float treeHeight = mm(Decoration.TREE.heightMm());
        canvas.moveDown(mm(ReportAssets.TREE_GAP_MM));
        canvas.ensureSpace(treeHeight);
        canvas.image(canvas.decorations.get(Decoration.TREE), canvas.left() + (canvas.width() - treeWidth) / 2,
                canvas.y() - treeHeight, treeWidth, treeHeight);
        canvas.moveDown(treeHeight);
    }

    // ------------------------------------------------------------------ building blocks

    private static void startSection(Canvas canvas, Section section, boolean landscape,
                                     Map<Section, PDPage> sectionPages) throws IOException {
        sectionPages.put(section, canvas.newPage(landscape));
        heading(canvas, section.heading());
    }

    /** An h2 of the stylesheet: 17 pt bold, a red rule 2 mm below and 4 mm of space after it. */
    private static void heading(Canvas canvas, String text) throws IOException {
        PDFont bold = canvas.fonts.bold();
        float leading = Theme.H2_SIZE * 1.45f;
        float top = canvas.y();
        canvas.text(text, bold, Theme.H2_SIZE, Theme.PINE, canvas.left(),
                top - Fonts.baselineOffset(bold, Theme.H2_SIZE, leading));
        float rule = top - leading - mm(2);
        canvas.line(Theme.CRIMSON, 0.8f, canvas.left(), rule, canvas.left() + canvas.width(), rule);
        // The holly sprig stands on the right end of the rule
        float hollyWidth = mm(Decoration.HOLLY.widthMm());
        canvas.image(canvas.decorations.get(Decoration.HOLLY), canvas.left() + canvas.width() - hollyWidth,
                rule + 0.4f, hollyWidth, mm(Decoration.HOLLY.heightMm()));
        canvas.moveDown(leading + mm(2) + mm(4));
    }

    private static void paragraph(Canvas canvas, String text) throws IOException {
        float height = Paragraphs.height(text, canvas.fonts.regular(), BODY_SIZE, BODY_LEADING, canvas.width());
        canvas.ensureSpace(height);
        Paragraphs.draw(canvas, text, canvas.fonts.regular(), BODY_SIZE, BODY_LEADING, Theme.PINE, canvas.left(),
                canvas.y(), canvas.width(), Paragraphs.Align.JUSTIFY);
        canvas.moveDown(height + PARAGRAPH_GAP);
    }

    private static Style shade(int index) {
        return index % 2 == 1 ? Style.SHADE : Style.NORMAL;
    }

    // ------------------------------------------------------------------ second pass: page furniture

    /** Every page but the cover gets the header and "Page X of Y", now that Y is known. */
    private static void headersAndFooters(PDDocument document, Fonts fonts, Decorations decorations,
                                          SalesReport report, List<PDPage> pages) throws IOException {
        PDFont font = fonts.regular();
        float size = MARGIN_TEXT_SIZE;
        float leading = size * 1.45f;
        try (Canvas canvas = new Canvas(document, fonts, decorations)) {
            for (int i = 1; i < pages.size(); i++) {
                canvas.appendTo(pages.get(i));
                float right = canvas.left() + canvas.width();
                float headerBaseline = canvas.top() + mm(4) + leading - Fonts.baselineOffset(font, size, leading);
                canvas.text(ReportText.header(), font, size, Theme.GREY_TEXT, canvas.left(), headerBaseline);
                canvas.text(report.quarter(), font, size, Theme.GREY_TEXT,
                        right - Fonts.width(font, size, report.quarter()), headerBaseline);
                float footerBaseline = MARGIN_BOTTOM - mm(4) - Fonts.baselineOffset(font, size, leading);
                canvas.text(ReportText.CONFIDENTIAL, font, size, Theme.GREY_TEXT, canvas.left(), footerBaseline);
                String pageOf = ReportText.pageOf(i + 1, pages.size());
                canvas.text(pageOf, font, size, Theme.PINE, right - Fonts.width(font, size, pageOf), footerBaseline);
            }
        }
    }

    private static void outline(PDDocument document, Map<Section, PDPage> sectionPages) {
        PDDocumentOutline outline = new PDDocumentOutline();
        for (Section section : Section.values()) {
            PDOutlineItem item = new PDOutlineItem();
            item.setTitle(section.heading());
            item.setDestination(top(sectionPages.get(section)));
            outline.addLast(item);
        }
        document.getDocumentCatalog().setDocumentOutline(outline);
    }

    /** An invisible link over {@code area}: to a page when {@code target} is set, to {@code uri} otherwise. */
    private static PDAnnotationLink link(PDRectangle area, PDPage target, String uri) {
        PDAnnotationLink link = new PDAnnotationLink();
        link.setRectangle(area);
        PDBorderStyleDictionary border = new PDBorderStyleDictionary();
        border.setWidth(0);
        link.setBorderStyle(border);
        // PDF/A requires annotations to be printable
        link.setPrinted(true);
        if (target != null) {
            link.setDestination(top(target));
        } else {
            PDActionURI action = new PDActionURI();
            action.setURI(uri);
            link.setAction(action);
        }
        return link;
    }

    private static PDPageXYZDestination top(PDPage page) {
        PDPageXYZDestination destination = new PDPageXYZDestination();
        destination.setPage(page);
        destination.setTop((int) page.getMediaBox().getHeight());
        return destination;
    }
}
