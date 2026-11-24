package com.example.pdf.openpdf;

import static com.example.pdf.openpdf.Theme.MARGIN_BOTTOM;
import static com.example.pdf.openpdf.Theme.MARGIN_LEFT;
import static com.example.pdf.openpdf.Theme.MARGIN_RIGHT;
import static com.example.pdf.openpdf.Theme.MARGIN_TEXT_SIZE;
import static com.example.pdf.openpdf.Theme.MARGIN_TOP;
import static com.example.pdf.openpdf.Theme.mm;

import java.awt.Color;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfTemplate;
import org.openpdf.text.pdf.PdfWriter;

import com.example.pdf.model.ReportText;
import com.example.pdf.model.Section;

/**
 * Header and footer of every page but the cover, plus the numbers nobody knows while writing: the total of
 * "Page X of Y" and the page of each section on the contents page.
 *
 * <p>All of them use the same trick: a {@link PdfTemplate} (a form XObject) is placed on the page at once, empty,
 * and its content is written later, when the number is known. The page only refers to the template, so the
 * number appears everywhere it was placed.
 */
final class PageFurniture extends PdfPageEventHelper {

    /** Wide enough for four digits. */
    private static final float NUMBER_BOX = 30;
    /** Wide enough for "Page 9999 of 9999" at the size of the footer. */
    private static final float FOOTER_BOX = 90;

    private final Theme theme;
    private final String quarter;
    private final Map<Section, PdfTemplate> sectionNumbers = new EnumMap<>(Section.class);
    /** The footer of each page from page 2 on, filled in when the document closes. */
    private final List<PdfTemplate> footers = new ArrayList<>();

    PageFurniture(Theme theme, String quarter) {
        this.theme = theme;
        this.quarter = quarter;
    }

    /** Places the empty page number of {@code section}, right-aligned to {@code right}, on the contents page. */
    void placeSectionNumber(PdfWriter writer, Section section, float right, float baseline, float size) {
        float descent = -theme.bold.getFontDescriptor(BaseFont.DESCENT, size);
        PdfTemplate template = writer.getDirectContent().createTemplate(NUMBER_BOX, size * 2);
        sectionNumbers.put(section, template);
        writer.getDirectContent().addTemplate(template, right - NUMBER_BOX, baseline - descent);
    }

    /** Called when a section starts: writes its page number into the template of the contents page. */
    void sectionStarts(Section section, int page, float size) {
        PdfTemplate template = sectionNumbers.get(section);
        float descent = -theme.bold.getFontDescriptor(BaseFont.DESCENT, size);
        template.beginText();
        template.setFontAndSize(theme.bold, size);
        template.setColorFill(Theme.CRIMSON);
        template.showTextAligned(Element.ALIGN_RIGHT, String.valueOf(page), NUMBER_BOX, descent, 0);
        template.endText();
    }

    @Override
    public void onEndPage(PdfWriter writer, Document document) {
        int page = writer.getPageNumber();
        if (page == 1) {
            return;
        }
        Rectangle size = writer.getPageSize();
        float right = size.getWidth() - MARGIN_RIGHT;
        float leading = MARGIN_TEXT_SIZE * 1.45f;
        float offset = Theme.baselineOffset(theme.regular, MARGIN_TEXT_SIZE, leading);
        float headerBaseline = size.getHeight() - MARGIN_TOP + mm(4) + leading - offset;
        float footerBaseline = MARGIN_BOTTOM - mm(4) - offset;

        PdfContentByte canvas = writer.getDirectContent();
        text(canvas, ReportText.header(), Element.ALIGN_LEFT, MARGIN_LEFT, headerBaseline, Theme.GREY_TEXT);
        text(canvas, quarter, Element.ALIGN_RIGHT, right, headerBaseline, Theme.GREY_TEXT);
        text(canvas, ReportText.CONFIDENTIAL, Element.ALIGN_LEFT, MARGIN_LEFT, footerBaseline, Theme.GREY_TEXT);

        // "Page X of Y" needs Y: an empty template now, the whole text right-aligned in it once the total is known
        float descent = -theme.regular.getFontDescriptor(BaseFont.DESCENT, MARGIN_TEXT_SIZE);
        PdfTemplate footer = canvas.createTemplate(FOOTER_BOX, MARGIN_TEXT_SIZE * 2);
        footers.add(footer);
        canvas.addTemplate(footer, right - FOOTER_BOX, footerBaseline - descent);
    }

    @Override
    public void onCloseDocument(PdfWriter writer, Document document) {
        float descent = -theme.regular.getFontDescriptor(BaseFont.DESCENT, MARGIN_TEXT_SIZE);
        // The writer has already moved past the last page when the document closes
        int pages = writer.getPageNumber() - 1;
        for (int i = 0; i < footers.size(); i++) {
            PdfTemplate footer = footers.get(i);
            footer.beginText();
            footer.setFontAndSize(theme.regular, MARGIN_TEXT_SIZE);
            footer.setColorFill(Theme.PINE);
            footer.showTextAligned(Element.ALIGN_RIGHT, ReportText.pageOf(i + 2, pages), FOOTER_BOX, descent, 0);
            footer.endText();
        }
    }

    private void text(PdfContentByte canvas, String text, int align, float x, float baseline, Color color) {
        canvas.beginText();
        canvas.setFontAndSize(theme.regular, MARGIN_TEXT_SIZE);
        canvas.setColorFill(color);
        canvas.showTextAligned(align, text, x, baseline, 0);
        canvas.endText();
    }
}
