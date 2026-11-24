package com.example.pdf.pdfbox;

import static com.example.pdf.pdfbox.Theme.MARGIN_BOTTOM;
import static com.example.pdf.pdfbox.Theme.MARGIN_LEFT;
import static com.example.pdf.pdfbox.Theme.MARGIN_RIGHT;
import static com.example.pdf.pdfbox.Theme.MARGIN_TOP;

import java.awt.Color;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

/**
 * The page flow PDFBox does not have: a current page, a cursor that moves down as content is drawn, and a new
 * page when the next block does not fit. Coordinates are PDF points with the origin at the bottom left.
 */
final class Canvas implements AutoCloseable {

    private static final PDRectangle A4_LANDSCAPE = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
    /** Control-point distance that turns four Bezier curves into a circle. */
    private static final float KAPPA = 0.5523f;

    final PDDocument document;
    final Fonts fonts;
    final Decorations decorations;
    private final List<PDPage> pages = new ArrayList<>();
    private PDPage page;
    private PDPageContentStream content;
    private float y;

    Canvas(PDDocument document, Fonts fonts, Decorations decorations) {
        this.document = document;
        this.fonts = fonts;
        this.decorations = decorations;
    }

    PDPage newPage(boolean landscape) throws IOException {
        closeContent();
        page = new PDPage(landscape ? A4_LANDSCAPE : PDRectangle.A4);
        document.addPage(page);
        pages.add(page);
        content = new PDPageContentStream(document, page);
        y = top();
        return page;
    }

    /** Draws on a page that already exists, over what it has: the second pass of the contents and the footers. */
    void appendTo(PDPage existing) throws IOException {
        closeContent();
        page = existing;
        content = new PDPageContentStream(document, page, PDPageContentStream.AppendMode.APPEND, true, true);
        y = top();
    }

    /** Starts a new page with the same orientation when {@code height} points do not fit above the bottom margin. */
    boolean ensureSpace(float height) throws IOException {
        if (y - height < MARGIN_BOTTOM) {
            newPage(landscape());
            return true;
        }
        return false;
    }

    PDPage page() {
        return page;
    }

    List<PDPage> pages() {
        return pages;
    }

    boolean landscape() {
        return page.getMediaBox().getWidth() > page.getMediaBox().getHeight();
    }

    float y() {
        return y;
    }

    void moveDown(float height) {
        y -= height;
    }

    float top() {
        return page.getMediaBox().getHeight() - MARGIN_TOP;
    }

    float left() {
        return MARGIN_LEFT;
    }

    float width() {
        return page.getMediaBox().getWidth() - MARGIN_LEFT - MARGIN_RIGHT;
    }

    // ------------------------------------------------------------------ drawing primitives

    void text(String text, PDFont font, float size, Color color, float x, float baseline) throws IOException {
        content.beginText();
        content.setFont(font, size);
        content.setNonStrokingColor(color);
        content.newLineAtOffset(x, baseline);
        content.showText(text);
        content.endText();
    }

    void fill(Color color, float x, float y, float width, float height) throws IOException {
        content.setNonStrokingColor(color);
        content.addRect(x, y, width, height);
        content.fill();
    }

    /** A rectangle with rounded corners: PDF only knows straight lines and Bezier curves. */
    void fillRounded(Color color, float x, float y, float width, float height, float radius) throws IOException {
        float r = radius;
        float k = r * KAPPA;
        content.setNonStrokingColor(color);
        content.moveTo(x + r, y);
        content.lineTo(x + width - r, y);
        content.curveTo(x + width - r + k, y, x + width, y + r - k, x + width, y + r);
        content.lineTo(x + width, y + height - r);
        content.curveTo(x + width, y + height - r + k, x + width - r + k, y + height, x + width - r, y + height);
        content.lineTo(x + r, y + height);
        content.curveTo(x + r - k, y + height, x, y + height - r + k, x, y + height - r);
        content.lineTo(x, y + r);
        content.curveTo(x, y + r - k, x + r - k, y, x + r, y);
        content.closePath();
        content.fill();
    }

    /**
     * The coloured border on one side of a rounded box: the same rounded shape, clipped to a strip. Drawing a
     * second shape over the box instead would leave an anti-aliased coloured fringe all around it.
     */
    void fillRoundedBorder(Color color, float x, float y, float width, float height, float radius, float stripX,
                           float stripY, float stripWidth, float stripHeight) throws IOException {
        content.saveGraphicsState();
        content.addRect(stripX, stripY, stripWidth, stripHeight);
        content.clip();
        fillRounded(color, x, y, width, height, radius);
        content.restoreGraphicsState();
    }

    void line(Color color, float lineWidth, float x1, float y1, float x2, float y2) throws IOException {
        content.setStrokingColor(color);
        content.setLineWidth(lineWidth);
        content.moveTo(x1, y1);
        content.lineTo(x2, y2);
        content.stroke();
    }

    void dottedLine(Color color, float lineWidth, float x1, float y1, float x2, float y2) throws IOException {
        content.saveGraphicsState();
        content.setLineDashPattern(new float[] {1, 1.5f}, 0);
        line(color, lineWidth, x1, y1, x2, y2);
        content.restoreGraphicsState();
    }

    void image(PDImageXObject image, float x, float y, float width, float height) throws IOException {
        content.drawImage(image, x, y, width, height);
    }

    private void closeContent() throws IOException {
        if (content != null) {
            content.close();
            content = null;
        }
    }

    @Override
    public void close() throws IOException {
        closeContent();
    }
}
