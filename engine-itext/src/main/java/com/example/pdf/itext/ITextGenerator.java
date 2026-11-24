package com.example.pdf.itext;

import static com.example.pdf.itext.Theme.BODY_SIZE;
import static com.example.pdf.itext.Theme.LINE_HEIGHT;
import static com.example.pdf.itext.Theme.MARGIN_BOTTOM;
import static com.example.pdf.itext.Theme.MARGIN_LEFT;
import static com.example.pdf.itext.Theme.MARGIN_RIGHT;
import static com.example.pdf.itext.Theme.MARGIN_TEXT_SIZE;
import static com.example.pdf.itext.Theme.MARGIN_TOP;
import static com.example.pdf.itext.Theme.PARAGRAPH_GAP;
import static com.example.pdf.itext.Theme.mm;

import java.awt.color.ColorSpace;
import java.awt.color.ICC_Profile;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.EnumMap;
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
import com.itextpdf.io.image.ImageDataFactory;
import com.itextpdf.kernel.colors.Color;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.pdf.PdfAConformance;
import com.itextpdf.kernel.pdf.PdfArray;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfDocumentInfo;
import com.itextpdf.kernel.pdf.PdfOutputIntent;
import com.itextpdf.kernel.pdf.PdfPage;
import com.itextpdf.kernel.pdf.PdfString;
import com.itextpdf.kernel.pdf.PdfUAConformance;
import com.itextpdf.kernel.pdf.PdfViewerPreferences;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.kernel.pdf.WriterProperties;
import com.itextpdf.kernel.pdf.action.PdfAction;
import com.itextpdf.kernel.pdf.annot.PdfAnnotation;
import com.itextpdf.kernel.pdf.canvas.CanvasArtifact;
import com.itextpdf.kernel.pdf.canvas.PdfCanvas;
import com.itextpdf.kernel.pdf.navigation.PdfDestination;
import com.itextpdf.kernel.pdf.tagging.StandardRoles;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.borders.Border;
import com.itextpdf.layout.borders.DottedBorder;
import com.itextpdf.layout.borders.SolidBorder;
import com.itextpdf.layout.element.AreaBreak;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Div;
import com.itextpdf.layout.element.Image;
import com.itextpdf.layout.element.Link;
import com.itextpdf.layout.element.ListItem;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.BorderCollapsePropertyValue;
import com.itextpdf.layout.properties.BorderRadius;
import com.itextpdf.layout.properties.HorizontalAlignment;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import com.itextpdf.layout.properties.VerticalAlignment;
import com.itextpdf.pdfa.PdfADocument;

/**
 * The report built with the layout API of iText Core. Content flows through a {@link Document} that is not
 * flushed page by page ({@code immediateFlush = false}), so that after the last section the generator can still
 * go back: it writes the contents page at the end and moves it to position 2, then stamps "Page X of Y" on every
 * page.
 *
 * <p>The document is PDF/A-2A and declares PDF/UA-1: iText tags every layout element (paragraphs, tables, lists,
 * images) by itself once the document is tagged; the generator only marks the decorations as artifacts and gives
 * images and links their alternative texts.
 */
public final class ITextGenerator implements PdfGenerator {

    /** How much of the standards the document carries. */
    public enum Variant {
        /** PDF/A-2A and PDF/UA-1: tagged. */
        DEFAULT,
        /** A plain PDF without tags: no accessibility and no archiving, to measure what tagging costs. */
        UNTAGGED
    }

    private final Variant variant;

    public ITextGenerator() {
        this(Variant.DEFAULT);
    }

    public ITextGenerator(Variant variant) {
        this.variant = variant;
    }

    @Override
    public String name() {
        return "itext";
    }

    @Override
    public void generate(SalesReport report, OutputStream out) throws IOException {
        PdfDocument pdf;
        if (variant == Variant.UNTAGGED) {
            pdf = new PdfDocument(new PdfWriter(out, new WriterProperties().setFullCompressionMode(true)));
        } else {
            // Tagging adds a structure element per paragraph and table cell (about 3,000 here); full compression
            // packs them into compressed object streams, which PDF/A-2 allows, and divides the file size by four
            PdfWriter writer = new PdfWriter(out, new WriterProperties().setFullCompressionMode(true)
                    .addPdfUaXmpMetadata(PdfUAConformance.PDF_UA_1));
            PdfOutputIntent intent = new PdfOutputIntent("Custom", "", "http://www.color.org", "sRGB IEC61966-2.1",
                    new ByteArrayInputStream(ICC_Profile.getInstance(ColorSpace.CS_sRGB).getData()));
            pdf = new PdfADocument(writer, PdfAConformance.PDF_A_2A, intent);
            pdf.setTagged();
        }
        metadata(pdf, report);
        Theme theme = new Theme();

        try (Document document = new Document(pdf, PageSize.A4, false)) {
            document.setMargins(MARGIN_TOP, MARGIN_RIGHT, MARGIN_BOTTOM, MARGIN_LEFT);
            document.setFont(theme.regular).setFontSize(BODY_SIZE).setFontColor(Theme.PINE);

            cover(document, pdf, theme, report);
            Map<Section, Integer> sectionPages = new EnumMap<>(Section.class);
            summary(document, pdf, theme, report, sectionPages);
            regions(document, pdf, theme, report, sectionPages);
            detail(document, pdf, theme, report, sectionPages);
            matrix(document, pdf, theme, report, sectionPages);
            notes(document, pdf, theme, sectionPages);
            contents(document, pdf, theme, sectionPages);
            headersAndFooters(document, pdf, theme, report);
        }
    }

    private static void metadata(PdfDocument pdf, SalesReport report) {
        PdfDocumentInfo info = pdf.getDocumentInfo();
        info.setTitle(ReportText.documentTitle(report));
        info.setAuthor(ReportText.AUTHOR);
        info.setSubject(ReportText.TITLE + " - " + ReportText.SUBTITLE);
        info.setKeywords(ReportText.KEYWORDS);
        info.setCreator(ReportText.COMPANY);
        pdf.getCatalog().setLang(new PdfString(ReportText.LANGUAGE));
        // PDF/UA: viewers must show the title, not the file name
        pdf.getCatalog().setViewerPreferences(new PdfViewerPreferences().setDisplayDocTitle(true));
    }

    // ------------------------------------------------------------------ cover

    private static void cover(Document document, PdfDocument pdf, Theme theme, SalesReport report) {
        float width = PageSize.A4.getWidth();
        float height = PageSize.A4.getHeight();
        float band = mm(135);

        Image logo = new Image(ImageDataFactory.create(ReportAssets.logoPng()))
                .scaleAbsolute(mm(30), mm(30)).setFixedPosition(1, mm(20), height - mm(60));
        logo.getAccessibilityProperties().setAlternateDescription(ReportText.LOGO_ALT);
        document.add(logo);
        document.add(line(ReportText.COMPANY, theme.bold, 13, Theme.WHITE, height - mm(68), 13 * LINE_HEIGHT));
        float garland = mm(Decoration.GARLAND.heightMm());
        float top = height - band - garland - mm(6);
        Paragraph title = line(ReportText.TITLE, theme.bold, 34, Theme.PINE, top, 34 * 1.15f);
        title.getAccessibilityProperties().setRole(StandardRoles.H1);
        document.add(title);
        top -= 34 * 1.15f + mm(4);
        document.add(line(report.quarter() + " · " + ReportText.SUBTITLE, theme.regular, 15, Theme.CRIMSON, top,
                15 * LINE_HEIGHT));
        top -= 15 * LINE_HEIGHT + mm(10);
        float rule = top - mm(1.5);
        top -= mm(1.5) + mm(8);
        for (String meta : List.of(ReportText.PREPARED_BY, ReportText.CONFIDENTIAL)) {
            document.add(line(meta, theme.regular, 10, Theme.GREY_TEXT, top, 10 * LINE_HEIGHT));
            top -= 10 * LINE_HEIGHT + mm(1.5);
        }
        top -= mm(8) - mm(1.5);
        document.add(line(ReportText.GREETING, theme.bold, 16, Theme.CRIMSON, top, 16 * LINE_HEIGHT));

        // The band, garland, scene and gold rule are decoration: drawn under the content and marked as artifacts,
        // so that PDF/UA does not expect them in the structure tree
        PdfPage page = pdf.getFirstPage();
        PdfCanvas canvas = new PdfCanvas(page.newContentStreamBefore(), page.getResources(), pdf);
        canvas.openTag(new CanvasArtifact());
        canvas.setFillColor(Theme.PINE).rectangle(0, height - band, width, band).fill();
        image(canvas, theme, Decoration.BAND, 0, height - band);
        image(canvas, theme, Decoration.GARLAND, 0, height - band - garland);
        image(canvas, theme, Decoration.SCENE, 0, 0);
        canvas.setFillColor(Theme.GOLD).rectangle(mm(20), rule, mm(40), mm(1.5)).fill();
        canvas.closeTag();
    }

    /** Draws a decoration at its natural size in millimetres, its lower left corner at (x, y). */
    private static void image(PdfCanvas canvas, Theme theme, Decoration decoration, float x, float y) {
        canvas.addXObjectWithTransformationMatrix(theme.decoration(decoration), mm(decoration.widthMm()), 0, 0,
                mm(decoration.heightMm()), x, y);
    }

    /** One line whose line box starts at {@code top} on the cover. */
    private static Paragraph line(String text, PdfFont font, float size, Color color, float top, float leading) {
        return new Paragraph(text).setFont(font).setFontSize(size).setFontColor(color)
                .setFixedLeading(leading).setMargin(0)
                .setFixedPosition(1, mm(20), top - leading, mm(170));
    }

    // ------------------------------------------------------------------ sections

    private static void summary(Document document, PdfDocument pdf, Theme theme, SalesReport report,
                                Map<Section, Integer> sectionPages) {
        startSection(document, pdf, theme, Section.SUMMARY, PageSize.A4, sectionPages);
        report.summary().forEach(text -> document.add(paragraph(text)));
        document.add(kpiCards(theme, report.kpis()));

        Div insight = new Div().setBackgroundColor(Theme.PINK)
                .setBorder(Border.NO_BORDER).setBorderLeft(new SolidBorder(Theme.CRIMSON, mm(1.5)))
                .setBorderRadius(new BorderRadius(mm(2)))
                .setPaddingTop(mm(4)).setPaddingRight(mm(5)).setPaddingBottom(mm(1)).setPaddingLeft(mm(5));
        insight.add(new Paragraph(ReportText.INSIGHT_TITLE).setFont(theme.bold).setFontColor(Theme.CRIMSON)
                .setFixedLeading(BODY_SIZE * LINE_HEIGHT).setMargin(0).setMarginBottom(mm(1)));
        insight.add(paragraph(report.insight()));
        document.add(insight);
    }

    /** Four cards in a table with separated borders: iText draws CSS-like rounded corners and border spacing. */
    private static Table kpiCards(Theme theme, List<Kpi> kpis) {
        Table table = new Table(UnitValue.createPercentArray(kpis.size())).useAllAvailableWidth()
                .setBorderCollapse(BorderCollapsePropertyValue.SEPARATE).setHorizontalBorderSpacing(mm(2.5))
                // The spacing also applies at both ends; negative margins align the cards with the text, as in CSS
                .setMarginLeft(-mm(2.5)).setMarginRight(-mm(2.5))
                .setMarginTop(mm(3)).setMarginBottom(mm(5));
        for (Kpi kpi : kpis) {
            Cell card = new Cell().setBackgroundColor(Theme.SHADE)
                    .setBorder(Border.NO_BORDER).setBorderTop(new SolidBorder(Theme.CRIMSON, mm(1.2)))
                    .setBorderRadius(new BorderRadius(mm(2.5)))
                    .setPaddingTop(mm(3.5)).setPaddingBottom(mm(3.5)).setPaddingLeft(mm(4)).setPaddingRight(mm(4));
            card.add(text(kpi.label(), theme.regular, 8, Theme.GREY_TEXT));
            card.add(text(kpi.value(), theme.bold, 13, Theme.PINE));
            card.add(text(kpi.change(), theme.bold, 8.5f, kpi.positive() ? Theme.GREEN : Theme.RED));
            table.addCell(card);
        }
        return table;
    }

    private static void regions(Document document, PdfDocument pdf, Theme theme, SalesReport report,
                                Map<Section, Integer> sectionPages) {
        startSection(document, pdf, theme, Section.REGIONS, PageSize.A4, sectionPages);
        document.add(paragraph(ReportText.REGIONS_INTRO));

        float width = PageSize.A4.getWidth() - MARGIN_LEFT - MARGIN_RIGHT;
        Image chart = new Image(ImageDataFactory.create(report.chartPng()))
                .scaleAbsolute(width, width * ChartRenderer.HEIGHT / ChartRenderer.WIDTH).setMarginTop(mm(4));
        chart.getAccessibilityProperties().setAlternateDescription(ReportText.CHART_ALT);
        document.add(chart);
        document.add(new Paragraph(ReportText.CHART_CAPTION).setFont(theme.italic).setFontSize(8)
                .setFontColor(Theme.GREY_TEXT).setTextAlignment(TextAlignment.CENTER).setFixedLeading(8 * LINE_HEIGHT)
                .setMarginTop(0).setMarginBottom(PARAGRAPH_GAP + mm(6)));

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

    private static void detail(Document document, PdfDocument pdf, Theme theme, SalesReport report,
                               Map<Section, Integer> sectionPages) {
        startSection(document, pdf, theme, Section.DETAIL, PageSize.A4, sectionPages);
        document.add(paragraph(ReportText.DETAIL_INTRO));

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

    private static void matrix(Document document, PdfDocument pdf, Theme theme, SalesReport report,
                               Map<Section, Integer> sectionPages) {
        startSection(document, pdf, theme, Section.MATRIX, PageSize.A4.rotate(), sectionPages);
        document.add(paragraph(ReportText.MATRIX_INTRO));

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
            table.table().addCell(table.cell(style, row.product(), 0, null, false));
            for (int m = 0; m < months; m++) {
                Color quarter = m >= months - 3 ? (style == Tables.Style.SHADE ? Theme.PINK_SHADE : Theme.PINK) : null;
                table.table().addCell(table.cell(style, Formats.wholeMoney(row.amounts().get(m)), m + 1, quarter, false));
            }
            table.table().addCell(table.cell(style, Formats.wholeMoney(row.total()), months + 1, null, true));
        }
        List<String> totals = new ArrayList<>();
        totals.add(ReportText.TOTAL_COLUMN);
        report.monthTotals().forEach(total -> totals.add(Formats.wholeMoney(total)));
        totals.add(Formats.wholeMoney(report.matrixTotal()));
        table.row(Tables.Style.GRAND, totals.toArray(String[]::new));
        document.add(table.table());
    }

    private static void notes(Document document, PdfDocument pdf, Theme theme, Map<Section, Integer> sectionPages) {
        startSection(document, pdf, theme, Section.NOTES, PageSize.A4, sectionPages);
        document.add(paragraph(ReportText.NOTES.get(0)));

        // A real list: iText tags it as L, LI, Lbl and LBody, the structure a screen reader announces
        com.itextpdf.layout.element.List bullets = new com.itextpdf.layout.element.List()
                .setListSymbol("•").setSymbolIndent(mm(3.5)).setMarginLeft(mm(6) - mm(3.5) - mm(1.5))
                .setMarginTop(0).setMarginBottom(mm(3));
        for (String text : ReportText.NOTE_BULLETS) {
            ListItem item = new ListItem();
            item.add(new Paragraph(text).setFixedLeading(BODY_SIZE * LINE_HEIGHT).setMargin(0).setMarginBottom(mm(1.5)));
            bullets.add(item);
        }
        document.add(bullets);
        document.add(paragraph(ReportText.NOTES.get(1)));

        Link link = new Link(ReportText.DASHBOARD_TEXT, PdfAction.createURI(ReportText.DASHBOARD_URL));
        accessible(link, ReportText.DASHBOARD_TEXT);
        document.add(new Paragraph(link.setFontColor(Theme.CRIMSON)).setFixedLeading(BODY_SIZE * LINE_HEIGHT)
                .setMargin(0));

        // A decorated tree closes the notes: an artifact, centred, kept whole on one page
        Image tree = new Image(theme.decoration(Decoration.TREE))
                .scaleAbsolute(mm(Decoration.TREE.widthMm()), mm(Decoration.TREE.heightMm()))
                .setHorizontalAlignment(HorizontalAlignment.CENTER).setMarginTop(mm(ReportAssets.TREE_GAP_MM))
                .setMarginBottom(0);
        tree.getAccessibilityProperties().setRole(StandardRoles.ARTIFACT);
        document.add(tree);
    }

    // ------------------------------------------------------------------ second pass: contents and furniture

    /**
     * The contents page is written last, when every section page is known, and then moved behind the cover.
     * Its links point to named destinations, which follow the pages when they move.
     */
    private static void contents(Document document, PdfDocument pdf, Theme theme, Map<Section, Integer> sectionPages) {
        document.add(new AreaBreak(PageSize.A4));
        document.add(heading(theme, ReportText.CONTENTS).setMarginBottom(mm(6)));
        // Read after the heading: an area break only creates the page when content arrives
        int contentsPage = pdf.getNumberOfPages();
        holly(pdf, theme, contentsPage);
        Table entries = new Table(UnitValue.createPercentArray(new float[] {85, 15})).useAllAvailableWidth();
        for (Section section : Section.values()) {
            // Every page after the cover moves one place down when the contents page goes in at position 2
            String number = String.valueOf(sectionPages.get(section) + 1);
            Link link = new Link(section.heading(), PdfAction.createGoTo(section.id()));
            accessible(link, section.heading());
            entries.addCell(entry(new Paragraph(link.setFontColor(Theme.PINE)).setFont(theme.regular), TextAlignment.LEFT));
            entries.addCell(entry(new Paragraph(number).setFont(theme.bold).setFontColor(Theme.CRIMSON),
                    TextAlignment.RIGHT));
        }
        document.add(entries);
        // The document defers drawing until it is flushed, addressing pages by number: moving a page before
        // that would draw every later page's content on the wrong page
        document.flush();
        pdf.movePage(contentsPage, 2);
    }

    private static Cell entry(Paragraph paragraph, TextAlignment alignment) {
        return new Cell().add(paragraph.setFontSize(11).setFixedLeading(11 * LINE_HEIGHT).setMargin(0))
                .setTextAlignment(alignment).setBorder(Border.NO_BORDER)
                .setBorderBottom(new DottedBorder(Theme.GREY_LINE, 0.5f))
                .setPaddingTop(mm(2.5)).setPaddingBottom(mm(2.5)).setPaddingLeft(0).setPaddingRight(0);
    }

    /** Header and footer on every page but the cover, tagged as artifacts: they repeat, they are not content. */
    private static void headersAndFooters(Document document, PdfDocument pdf, Theme theme, SalesReport report) {
        int pages = pdf.getNumberOfPages();
        for (int i = 2; i <= pages; i++) {
            PageSize size = new PageSize(pdf.getPage(i).getPageSize());
            float right = size.getWidth() - MARGIN_RIGHT;
            float header = size.getHeight() - MARGIN_TOP + mm(4);
            float footer = MARGIN_BOTTOM - mm(4);
            furniture(document, theme, ReportText.header(), Theme.GREY_TEXT, MARGIN_LEFT, header, i, TextAlignment.LEFT,
                    VerticalAlignment.BOTTOM);
            furniture(document, theme, report.quarter(), Theme.GREY_TEXT, right, header, i, TextAlignment.RIGHT,
                    VerticalAlignment.BOTTOM);
            furniture(document, theme, ReportText.CONFIDENTIAL, Theme.GREY_TEXT, MARGIN_LEFT, footer, i,
                    TextAlignment.LEFT, VerticalAlignment.TOP);
            furniture(document, theme, ReportText.pageOf(i, pages), Theme.PINE, right, footer, i, TextAlignment.RIGHT,
                    VerticalAlignment.TOP);
        }
    }

    private static void furniture(Document document, Theme theme, String text, Color color, float x, float y, int page,
                                  TextAlignment alignment, VerticalAlignment vertical) {
        Paragraph paragraph = new Paragraph(text).setFont(theme.regular).setFontSize(MARGIN_TEXT_SIZE).setFontColor(color)
                .setFixedLeading(MARGIN_TEXT_SIZE * 1.2f).setMargin(0);
        paragraph.getAccessibilityProperties().setRole(StandardRoles.ARTIFACT);
        document.showTextAligned(paragraph, x, y, page, alignment, vertical, 0);
    }

    // ------------------------------------------------------------------ building blocks

    /** New page, an H2 heading that is also a named destination and a bookmark, and the page it landed on. */
    private static void startSection(Document document, PdfDocument pdf, Theme theme, Section section, PageSize size,
                                     Map<Section, Integer> sectionPages) {
        document.add(new AreaBreak(size));
        Paragraph heading = heading(theme, section.heading());
        heading.setDestination(section.id());
        document.add(heading);
        holly(pdf, theme, pdf.getNumberOfPages());
        sectionPages.put(section, pdf.getNumberOfPages());
        pdf.getOutlines(false).addOutline(section.heading())
                .addDestination(PdfDestination.makeDestination(new PdfString(section.id())));
    }

    /**
     * The holly sprig stands on the right end of the heading rule. The heading is one line at the top of the
     * text area, so the rule sits a fixed distance below it. Drawn under the content as an artifact.
     */
    private static void holly(PdfDocument pdf, Theme theme, int pageNumber) {
        PdfPage page = pdf.getPage(pageNumber);
        float rule = page.getPageSize().getTop() - MARGIN_TOP - Theme.H2_SIZE * LINE_HEIGHT - mm(2);
        float x = page.getPageSize().getRight() - MARGIN_RIGHT - mm(Decoration.HOLLY.widthMm());
        PdfCanvas canvas = new PdfCanvas(page.newContentStreamBefore(), page.getResources(), pdf);
        canvas.openTag(new CanvasArtifact());
        image(canvas, theme, Decoration.HOLLY, x, rule);
        canvas.closeTag();
    }

    private static Paragraph heading(Theme theme, String text) {
        Paragraph heading = new Paragraph(text).setFont(theme.bold).setFontSize(Theme.H2_SIZE).setFontColor(Theme.PINE)
                .setFixedLeading(Theme.H2_SIZE * LINE_HEIGHT).setMargin(0).setMarginBottom(mm(4)).setPaddingBottom(mm(2))
                .setBorderBottom(new SolidBorder(Theme.CRIMSON, 0.8f));
        heading.getAccessibilityProperties().setRole(StandardRoles.H2);
        return heading;
    }

    /**
     * Fixed leading, size x 1.45 as in the stylesheet. iText's multiplied leading multiplies the font's own line
     * height (ascender minus descender, 1.36 em for Noto Sans), not the font size as CSS does: 35 % more space.
     */
    private static Paragraph paragraph(String text) {
        return new Paragraph(text).setTextAlignment(TextAlignment.JUSTIFIED).setFixedLeading(BODY_SIZE * LINE_HEIGHT)
                .setMargin(0).setMarginBottom(PARAGRAPH_GAP);
    }

    private static Paragraph text(String text, PdfFont font, float size, Color color) {
        return new Paragraph(text).setFont(font).setFontSize(size).setFontColor(color)
                .setFixedLeading(size * LINE_HEIGHT).setMargin(0);
    }

    /** PDF/A wants every annotation printable, PDF/UA wants every link described; no visible border. */
    private static void accessible(Link link, String description) {
        link.getLinkAnnotation().setFlags(PdfAnnotation.PRINT);
        link.getLinkAnnotation().setBorder(new PdfArray(new float[] {0, 0, 0}));
        link.getLinkAnnotation().setContents(description);
        link.getAccessibilityProperties().setAlternateDescription(description);
    }
}
