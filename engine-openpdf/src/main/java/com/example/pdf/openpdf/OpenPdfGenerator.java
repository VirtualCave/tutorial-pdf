package com.example.pdf.openpdf;

import static com.example.pdf.openpdf.Theme.BODY_SIZE;
import static com.example.pdf.openpdf.Theme.LINE_HEIGHT;
import static com.example.pdf.openpdf.Theme.MARGIN_BOTTOM;
import static com.example.pdf.openpdf.Theme.MARGIN_LEFT;
import static com.example.pdf.openpdf.Theme.MARGIN_RIGHT;
import static com.example.pdf.openpdf.Theme.MARGIN_TOP;
import static com.example.pdf.openpdf.Theme.PARAGRAPH_GAP;
import static com.example.pdf.openpdf.Theme.mm;

import java.awt.Color;
import java.awt.color.ColorSpace;
import java.awt.color.ICC_Profile;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;

import org.openpdf.text.Chunk;
import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.Image;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.PdfAction;
import org.openpdf.text.pdf.PdfAnnotation;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfOutline;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfString;
import org.openpdf.text.pdf.PdfWriter;

import com.example.pdf.model.ChartRenderer;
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

/**
 * The report built with the document API of OpenPDF: paragraphs, lists and tables flow from page to page by
 * themselves, while the cover and the contents page are drawn at fixed positions.
 *
 * <p>The numbers that are only known at the end (the total pages, the page of each section) go into templates
 * that {@link PageFurniture} fills later, so one pass is enough.
 */
public final class OpenPdfGenerator implements PdfGenerator {

    /** How the file is written. */
    public enum Variant {
        DEFAULT,
        /** Objects packed into compressed object streams (PDF 1.5): a smaller file, which PDF/A-2 allows. */
        FULL_COMPRESSION
    }

    private final Variant variant;

    public OpenPdfGenerator() {
        this(Variant.DEFAULT);
    }

    public OpenPdfGenerator(Variant variant) {
        this.variant = variant;
    }

    @Override
    public String name() {
        return "openpdf";
    }

    @Override
    public void generate(SalesReport report, OutputStream out) throws IOException, DocumentException {
        Theme theme = new Theme();
        Document document = new Document(PageSize.A4, MARGIN_LEFT, MARGIN_RIGHT, MARGIN_TOP, MARGIN_BOTTOM);
        PdfWriter writer = PdfWriter.getInstance(document, out);
        PageFurniture furniture = new PageFurniture(theme, report.quarter());
        writer.setPageEvent(furniture);

        // Metadata must be set before the document opens: the XMP packet of PDF/A is built from it
        document.addTitle(ReportText.documentTitle(report));
        document.addAuthor(ReportText.AUTHOR);
        document.addSubject(ReportText.TITLE + " - " + ReportText.SUBTITLE);
        document.addKeywords(ReportText.KEYWORDS);
        document.addCreator(ReportText.COMPANY);
        writer.setPdfVersion(PdfWriter.VERSION_1_7);
        if (variant == Variant.FULL_COMPRESSION) {
            writer.setFullCompression();
        }
        writer.setPDFXConformance(PdfWriter.PDFA2U);
        writer.createXmpMetadata();
        document.open();
        try {
            writer.getExtraCatalog().put(PdfName.LANG, new PdfString(ReportText.LANGUAGE));
            writer.setOutputIntents("Custom", "", "http://www.color.org", "sRGB IEC61966-2.1",
                    ICC_Profile.getInstance(ColorSpace.CS_sRGB));

            cover(document, writer, theme, report);
            document.newPage();
            contents(writer, theme, furniture);
            summary(document, writer, theme, furniture, report);
            regions(document, writer, theme, furniture, report);
            detail(document, writer, theme, furniture, report);
            document.setPageSize(PageSize.A4.rotate());
            matrix(document, writer, theme, furniture, report);
            document.setPageSize(PageSize.A4);
            notes(document, writer, theme, furniture);
        } catch (IOException | RuntimeException e) {
            // Closing a half-built document can fail too: keep the first error, the one that explains the problem
            try {
                document.close();
            } catch (RuntimeException closing) {
                e.addSuppressed(closing);
            }
            throw e;
        }
        document.close();
    }

    // ------------------------------------------------------------------ cover and contents (fixed positions)

    private static void cover(Document document, PdfWriter writer, Theme theme, SalesReport report)
            throws DocumentException, IOException {
        float width = PageSize.A4.getWidth();
        float height = PageSize.A4.getHeight();
        PdfContentByte under = writer.getDirectContentUnder();
        float band = mm(ReportAssets.Decoration.BAND.heightMm());
        float garland = mm(ReportAssets.Decoration.GARLAND.heightMm());
        under.setColorFill(Theme.PINE);
        under.rectangle(0, height - band, width, band);
        under.fill();
        theme.draw(under, ReportAssets.Decoration.BAND, 0, height - band);
        theme.draw(under, ReportAssets.Decoration.GARLAND, 0, height - band - garland);
        theme.draw(under, ReportAssets.Decoration.SCENE, 0, 0);

        // OpenPDF rejects the soft mask (alpha channel) of an image under every PDF/A level, although PDF/A-2
        // allows it: the logo is flattened onto the pine band it sits on, which looks the same
        Image logo = Image.getInstance(ImageIO.read(new ByteArrayInputStream(ReportAssets.logoPng())), Theme.PINE);
        logo.scaleAbsolute(mm(30), mm(30));
        logo.setAbsolutePosition(mm(20), height - mm(60));
        logo.setAlt(ReportText.LOGO_ALT);
        document.add(logo);

        PdfContentByte canvas = writer.getDirectContent();
        float top = height - mm(68);
        line(canvas, ReportText.COMPANY, theme.bold, 13, Theme.WHITE, mm(20), top, 13 * LINE_HEIGHT);
        top = height - band - garland - mm(6);
        line(canvas, ReportText.TITLE, theme.bold, 34, Theme.PINE, mm(20), top, 34 * 1.15f);
        top -= 34 * 1.15f + mm(4);
        line(canvas, report.quarter() + " · " + ReportText.SUBTITLE, theme.regular, 15, Theme.CRIMSON, mm(20), top,
                15 * LINE_HEIGHT);
        top -= 15 * LINE_HEIGHT + mm(10);
        canvas.setColorFill(Theme.GOLD);
        canvas.rectangle(mm(20), top - mm(1.5), mm(40), mm(1.5));
        canvas.fill();
        top -= mm(1.5) + mm(8);
        for (String meta : List.of(ReportText.PREPARED_BY, ReportText.CONFIDENTIAL)) {
            line(canvas, meta, theme.regular, 10, Theme.GREY_TEXT, mm(20), top, 10 * LINE_HEIGHT);
            top -= 10 * LINE_HEIGHT + mm(1.5);
        }
        top -= mm(8) - mm(1.5);
        line(canvas, ReportText.GREETING, theme.bold, 16, Theme.CRIMSON, mm(20), top, 16 * LINE_HEIGHT);
    }

    /**
     * Each entry gets an empty template for its page number; {@link PageFurniture} writes the number when the
     * section starts.
     */
    private static void contents(PdfWriter writer, Theme theme, PageFurniture furniture) {
        PdfContentByte canvas = writer.getDirectContent();
        float left = MARGIN_LEFT;
        float right = PageSize.A4.getWidth() - MARGIN_RIGHT;
        float top = PageSize.A4.getHeight() - MARGIN_TOP;
        float leading = Theme.H2_SIZE * LINE_HEIGHT;
        line(canvas, ReportText.CONTENTS, theme.bold, Theme.H2_SIZE, Theme.PINE, left, top, leading);
        top -= leading + mm(2);
        rule(canvas, Theme.CRIMSON, 0.8f, left, right, top, false);
        top -= mm(6);

        float size = 11;
        leading = size * LINE_HEIGHT;
        float rowHeight = leading + mm(5);
        for (Section section : Section.values()) {
            float baseline = top - mm(2.5) - Theme.baselineOffset(theme.regular, size, leading);
            line(canvas, section.heading(), theme.regular, size, Theme.PINE, left, top - mm(2.5), leading);
            furniture.placeSectionNumber(writer, section, right, baseline, size);
            rule(canvas, Theme.GREY_LINE, 0.5f, left, right, top - rowHeight, true);
            // An annotation of our own instead of canvas.setAction: PDF/A requires the print flag, which
            // OpenPDF does not set on the links it creates
            PdfAnnotation link = new PdfAnnotation(writer, left, top - rowHeight, right, top,
                    PdfAction.gotoLocalPage(section.id(), false));
            link.setFlags(PdfAnnotation.FLAGS_PRINT);
            writer.addAnnotation(link);
            top -= rowHeight;
        }
        // Nothing went through the document flow: without this the writer would drop the page as empty
        writer.setPageEmpty(false);
    }

    // ------------------------------------------------------------------ sections (document flow)

    private static void summary(Document document, PdfWriter writer, Theme theme, PageFurniture furniture,
                                SalesReport report) throws DocumentException {
        startSection(document, writer, theme, furniture, Section.SUMMARY);
        for (String text : report.summary()) {
            document.add(paragraph(text, theme.body()));
        }
        document.add(kpiCards(theme, report.kpis()));

        PdfPCell box = new PdfPCell();
        box.setBorder(Rectangle.NO_BORDER);
        box.setPadding(0);
        box.setPaddingTop(mm(4));
        box.setPaddingLeft(mm(1.5) + mm(5));
        box.setPaddingRight(mm(5));
        box.setPaddingBottom(mm(1));
        box.setCellEvent(new RoundedBox(Theme.PINK, Theme.CRIMSON, RoundedBox.Side.LEFT, mm(1.5), mm(2)));
        Paragraph title = new Paragraph(BODY_SIZE * LINE_HEIGHT, ReportText.INSIGHT_TITLE,
                theme.font(theme.bold, BODY_SIZE, Theme.CRIMSON));
        title.setSpacingAfter(mm(1));
        box.addElement(title);
        box.addElement(paragraph(report.insight(), theme.body()));
        PdfPTable insight = fullWidth(1);
        insight.addCell(box);
        document.add(insight);
    }

    /** Four cards separated by narrow empty columns: PdfPTable has no border spacing. */
    private static PdfPTable kpiCards(Theme theme, List<Kpi> kpis) throws DocumentException {
        float gap = mm(2.5);
        float card = (PageSize.A4.getWidth() - MARGIN_LEFT - MARGIN_RIGHT - 3 * gap) / 4;
        PdfPTable table = new PdfPTable(7);
        table.setTotalWidth(new float[] {card, gap, card, gap, card, gap, card});
        table.setLockedWidth(true);
        table.setSpacingBefore(mm(3));
        table.setSpacingAfter(mm(5));
        for (int i = 0; i < kpis.size(); i++) {
            Kpi kpi = kpis.get(i);
            PdfPCell cell = new PdfPCell();
            cell.setBorder(Rectangle.NO_BORDER);
            cell.setPaddingTop(mm(1.2) + mm(3.5));
            cell.setPaddingBottom(mm(3.5));
            cell.setPaddingLeft(mm(4));
            cell.setPaddingRight(mm(4));
            cell.setCellEvent(new RoundedBox(Theme.SHADE, Theme.CRIMSON, RoundedBox.Side.TOP, mm(1.2), mm(2.5)));
            cell.addElement(new Paragraph(8 * LINE_HEIGHT, kpi.label(), theme.font(theme.regular, 8, Theme.GREY_TEXT)));
            cell.addElement(new Paragraph(13 * LINE_HEIGHT, kpi.value(), theme.font(theme.bold, 13, Theme.PINE)));
            cell.addElement(new Paragraph(8.5f * LINE_HEIGHT, kpi.change(),
                    theme.font(theme.bold, 8.5f, kpi.positive() ? Theme.GREEN : Theme.RED)));
            table.addCell(cell);
            if (i < kpis.size() - 1) {
                PdfPCell spacer = new PdfPCell();
                spacer.setBorder(Rectangle.NO_BORDER);
                table.addCell(spacer);
            }
        }
        return table;
    }

    private static void regions(Document document, PdfWriter writer, Theme theme, PageFurniture furniture,
                                SalesReport report) throws DocumentException, IOException {
        startSection(document, writer, theme, furniture, Section.REGIONS);
        document.add(paragraph(ReportText.REGIONS_INTRO, theme.body()));

        float width = PageSize.A4.getWidth() - MARGIN_LEFT - MARGIN_RIGHT;
        Image chart = Image.getInstance(report.chartPng());
        chart.scaleAbsolute(width, width * ChartRenderer.HEIGHT / ChartRenderer.WIDTH);
        chart.setSpacingBefore(mm(4));
        chart.setAlt(ReportText.CHART_ALT);
        document.add(chart);
        Paragraph caption = new Paragraph(8 * LINE_HEIGHT, ReportText.CHART_CAPTION,
                theme.font(theme.italic, 8, Theme.GREY_TEXT));
        caption.setAlignment(Element.ALIGN_CENTER);
        caption.setSpacingAfter(PARAGRAPH_GAP + mm(6));
        document.add(caption);

        Tables table = new Tables(theme, new float[] {28, 16, 16, 22, 18}, new boolean[] {false, true, true, true, true},
                Theme.TABLE_SIZE, mm(2), ReportText.REGION_COLUMNS);
        List<RegionSales> regions = report.regions();
        for (int i = 0; i < regions.size(); i++) {
            RegionSales r = regions.get(i);
            table.row(Tables.shade(i), r.region(), Formats.number(r.lines().size()), Formats.number(r.units()),
                    Formats.money(r.subtotal()), Formats.share(r.subtotal(), report.grandTotal()));
        }
        table.row(Tables.Style.GRAND, ReportText.GRAND_TOTAL, Formats.number(report.lineCount()),
                Formats.number(report.units()), Formats.money(report.grandTotal()),
                Formats.share(report.grandTotal(), report.grandTotal()));
        document.add(table.table());
    }

    private static void detail(Document document, PdfWriter writer, Theme theme, PageFurniture furniture,
                               SalesReport report) throws DocumentException {
        startSection(document, writer, theme, furniture, Section.DETAIL);
        document.add(paragraph(ReportText.DETAIL_INTRO, theme.body()));

        // The same shares as the stylesheet and the other programmatic engines
        Tables table = new Tables(theme, new float[] {12.5f, 11.5f, 20, 25.5f, 7, 10, 13.5f},
                new boolean[] {false, false, false, false, true, true, true}, Theme.TABLE_SIZE, mm(1.5),
                ReportText.DETAIL_COLUMNS);
        for (RegionSales region : report.regions()) {
            table.spanning(Tables.Style.GROUP, ReportText.regionHeader(region), 7);
            List<SaleLine> lines = region.lines();
            for (int i = 0; i < lines.size(); i++) {
                SaleLine line = lines.get(i);
                table.row(Tables.shade(i), line.invoice(), Formats.date(line.date()), line.customer(), line.product(),
                        String.valueOf(line.units()), Formats.money(line.unitPrice()), Formats.money(line.amount()));
            }
            table.totalRow(Tables.Style.SUBTOTAL, ReportText.subtotal(region.region()), Formats.number(region.units()),
                    Formats.money(region.subtotal()));
        }
        table.totalRow(Tables.Style.GRAND, ReportText.GRAND_TOTAL, Formats.number(report.units()),
                Formats.money(report.grandTotal()));
        document.add(table.table());
    }

    private static void matrix(Document document, PdfWriter writer, Theme theme, PageFurniture furniture,
                               SalesReport report) throws DocumentException {
        startSection(document, writer, theme, furniture, Section.MATRIX);
        document.add(paragraph(ReportText.MATRIX_INTRO, theme.body()));

        int months = report.months().size();
        float[] widths = new float[months + 2];
        boolean[] numeric = new boolean[months + 2];
        widths[0] = 20;
        for (int i = 1; i < widths.length; i++) {
            widths[i] = 80f / (months + 1);
            numeric[i] = true;
        }
        List<String> header = new ArrayList<>();
        header.add(ReportText.MATRIX_PRODUCT_COLUMN);
        header.addAll(report.months());
        header.add(ReportText.TOTAL_COLUMN);
        Tables table = new Tables(theme, widths, numeric, Theme.MATRIX_SIZE, mm(1.2), header);
        List<ProductMonthRow> rows = report.matrix();
        for (int r = 0; r < rows.size(); r++) {
            ProductMonthRow row = rows.get(r);
            Tables.Style style = Tables.shade(r);
            List<PdfPCell> cells = new ArrayList<>();
            cells.add(table.cell(style, row.product(), 0, null, false));
            for (int m = 0; m < months; m++) {
                Color quarter = m >= months - 3 ? (style == Tables.Style.SHADE ? Theme.PINK_SHADE : Theme.PINK) : null;
                cells.add(table.cell(style, Formats.wholeMoney(row.amounts().get(m)), m + 1, quarter, false));
            }
            cells.add(table.cell(style, Formats.wholeMoney(row.total()), months + 1, null, true));
            cells.forEach(table.table()::addCell);
        }
        List<String> totals = new ArrayList<>();
        totals.add(ReportText.TOTAL_COLUMN);
        report.monthTotals().forEach(total -> totals.add(Formats.wholeMoney(total)));
        totals.add(Formats.wholeMoney(report.matrixTotal()));
        table.row(Tables.Style.GRAND, totals.toArray(String[]::new));
        document.add(table.table());
    }

    private static void notes(Document document, PdfWriter writer, Theme theme, PageFurniture furniture)
            throws DocumentException {
        startSection(document, writer, theme, furniture, Section.NOTES);
        document.add(paragraph(ReportText.NOTES.get(0), theme.body()));

        // A two-column table instead of org.openpdf.text.List: the list writes the first letter of each item in a
        // text run of its own, and text extraction (search, copy, screen readers) then reads "S ource"
        float indent = mm(6);
        PdfPTable bullets = new PdfPTable(2);
        bullets.setTotalWidth(new float[] {indent, PageSize.A4.getWidth() - MARGIN_LEFT - MARGIN_RIGHT - indent});
        bullets.setLockedWidth(true);
        bullets.setSpacingAfter(mm(3) - mm(1.5));
        for (String text : ReportText.NOTE_BULLETS) {
            PdfPCell symbol = new PdfPCell(new Phrase(BODY_SIZE * LINE_HEIGHT, "•", theme.body()));
            symbol.setBorder(Rectangle.NO_BORDER);
            symbol.setPadding(0);
            symbol.setPaddingLeft(indent - mm(3.5));
            symbol.setPaddingBottom(mm(1.5));
            bullets.addCell(symbol);
            PdfPCell item = new PdfPCell(new Phrase(BODY_SIZE * LINE_HEIGHT, text, theme.body()));
            item.setBorder(Rectangle.NO_BORDER);
            item.setPadding(0);
            item.setPaddingBottom(mm(1.5));
            bullets.addCell(item);
        }
        document.add(bullets);

        document.add(paragraph(ReportText.NOTES.get(1), theme.body()));
        Chunk link = new Chunk(ReportText.DASHBOARD_TEXT, theme.font(theme.regular, BODY_SIZE, Theme.CRIMSON));
        link.setAnchor(ReportText.DASHBOARD_URL);
        document.add(new Paragraph(BODY_SIZE * LINE_HEIGHT, link));

        // A one-cell table keeps the tree whole on a page; the gap above it is the table's spacing
        PdfPCell tree = new PdfPCell(theme.decoration(ReportAssets.Decoration.TREE), false);
        tree.setBorder(Rectangle.NO_BORDER);
        tree.setPadding(0);
        PdfPTable treeTable = new PdfPTable(1);
        treeTable.setTotalWidth(mm(ReportAssets.Decoration.TREE.widthMm()));
        treeTable.setLockedWidth(true);
        treeTable.setKeepTogether(true);
        treeTable.setSpacingBefore(mm(ReportAssets.TREE_GAP_MM));
        treeTable.addCell(tree);
        document.add(treeTable);
    }

    // ------------------------------------------------------------------ building blocks

    /**
     * New page, heading with a named destination (the target of the contents links and the bookmark), and the
     * page number handed to the contents page.
     */
    private static void startSection(Document document, PdfWriter writer, Theme theme, PageFurniture furniture,
                                     Section section) throws DocumentException {
        document.newPage();
        Chunk title = new Chunk(section.heading(), theme.font(theme.bold, Theme.H2_SIZE, Theme.PINE));
        title.setLocalDestination(section.id());
        PdfPCell cell = new PdfPCell(new Phrase(Theme.H2_SIZE * LINE_HEIGHT, title));
        cell.setBorder(Rectangle.BOTTOM);
        cell.setBorderWidthBottom(0.8f);
        cell.setBorderColorBottom(Theme.CRIMSON);
        cell.setPadding(0);
        // The rule sits where CSS puts it: half-leading and 2 mm of padding below the descenders
        cell.setPaddingBottom(mm(2.25));
        cell.setUseAscender(true);
        cell.setUseDescender(true);
        // The holly stands on the rule at the right end of the heading
        cell.setCellEvent((c, position, canvases) -> {
            try {
                theme.draw(canvases[PdfPTable.TEXTCANVAS], ReportAssets.Decoration.HOLLY,
                        position.getRight() - mm(ReportAssets.Decoration.HOLLY.widthMm()), position.getBottom() + 0.8f);
            } catch (DocumentException e) {
                throw new IllegalStateException(e);
            }
        });
        PdfPTable heading = fullWidth(1);
        heading.setSpacingAfter(mm(4));
        heading.addCell(cell);
        document.add(heading);

        new PdfOutline(writer.getRootOutline(), PdfAction.gotoLocalPage(section.id(), false), section.heading());
        furniture.sectionStarts(section, writer.getPageNumber(), 11);
    }

    private static Paragraph paragraph(String text, Font font) {
        Paragraph paragraph = new Paragraph(BODY_SIZE * LINE_HEIGHT, text, font);
        paragraph.setAlignment(Element.ALIGN_JUSTIFIED);
        paragraph.setSpacingAfter(PARAGRAPH_GAP);
        return paragraph;
    }

    private static PdfPTable fullWidth(int columns) {
        PdfPTable table = new PdfPTable(columns);
        table.setWidthPercentage(100);
        return table;
    }

    /** One line of text whose line box starts at {@code top}, as on the cover and contents page of the CSS. */
    private static void line(PdfContentByte canvas, String text, BaseFont font, float size, Color color, float x,
                             float top, float leading) {
        canvas.beginText();
        canvas.setFontAndSize(font, size);
        canvas.setColorFill(color);
        canvas.showTextAligned(Element.ALIGN_LEFT, text, x, top - Theme.baselineOffset(font, size, leading), 0);
        canvas.endText();
    }

    private static void rule(PdfContentByte canvas, Color color, float width, float left, float right, float y,
                             boolean dotted) {
        canvas.saveState();
        canvas.setColorStroke(color);
        canvas.setLineWidth(width);
        if (dotted) {
            canvas.setLineDash(1, 1.5f, 0);
        }
        canvas.moveTo(left, y);
        canvas.lineTo(right, y);
        canvas.stroke();
        canvas.restoreState();
    }
}
