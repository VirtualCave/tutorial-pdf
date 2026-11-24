package com.example.pdf.openpdf;

import java.awt.Color;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;

import org.openpdf.text.DocumentException;
import org.openpdf.text.Font;
import org.openpdf.text.Image;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.PdfContentByte;

import com.example.pdf.model.ReportAssets;

/** The design of the shared stylesheet in OpenPDF terms: colours, sizes in points and the three fonts. */
final class Theme {

    static final Color PINE = new Color(0x123B2A);
    static final Color CRIMSON = new Color(0xC62828);
    static final Color GOLD = new Color(0xD4A017);
    static final Color GREY_TEXT = new Color(0x5F6B63);
    static final Color GREY_LINE = new Color(0x8F9A92);
    static final Color RULE = new Color(0xDCE3DD);
    static final Color SHADE = new Color(0xF3F6F1);
    static final Color GROUP = new Color(0xE1EADF);
    static final Color PINK = new Color(0xFBECEC);
    static final Color PINK_SHADE = new Color(0xF4D9D9);
    static final Color GREEN = new Color(0x1B7F4C);
    static final Color RED = new Color(0xB3261E);
    static final Color WHITE = Color.WHITE;

    static final float MARGIN_TOP = mm(22);
    static final float MARGIN_RIGHT = mm(18);
    static final float MARGIN_BOTTOM = mm(20);
    static final float MARGIN_LEFT = mm(18);

    static final float BODY_SIZE = 9.5f;
    static final float LINE_HEIGHT = 1.45f;
    static final float PARAGRAPH_GAP = mm(3);
    static final float H2_SIZE = 17;
    static final float TABLE_SIZE = 8;
    static final float MATRIX_SIZE = 7;
    static final float MARGIN_TEXT_SIZE = 7.5f;

    final BaseFont regular;
    final BaseFont bold;
    final BaseFont italic;
    /** One image object per decoration: drawing it again (the holly, six times) reuses the same XObject. */
    private final Map<ReportAssets.Decoration, Image> decorations = new EnumMap<>(ReportAssets.Decoration.class);

    /**
     * Noto Sans as Identity-H fonts: Unicode text, only the used glyphs embedded. The {@code cached} flag keeps
     * the parsed font in a static cache, so the second document does not read the 600 KB files again.
     */
    Theme() throws IOException, DocumentException {
        regular = load(ReportAssets.FontStyle.REGULAR);
        bold = load(ReportAssets.FontStyle.BOLD);
        italic = load(ReportAssets.FontStyle.ITALIC);
    }

    /** The opaque PNG of {@code decoration}, scaled to its size in the design. */
    Image decoration(ReportAssets.Decoration decoration) {
        return decorations.computeIfAbsent(decoration, d -> {
            try {
                Image image = Image.getInstance(d.png());
                image.scaleAbsolute(mm(d.widthMm()), mm(d.heightMm()));
                return image;
            } catch (IOException | DocumentException e) {
                throw new IllegalStateException("Cannot load decoration " + d.file(), e);
            }
        });
    }

    /** Draws {@code decoration} with its lower left corner at ({@code x}, {@code y}). */
    void draw(PdfContentByte canvas, ReportAssets.Decoration decoration, float x, float y) throws DocumentException {
        canvas.addImage(decoration(decoration), mm(decoration.widthMm()), 0, 0, mm(decoration.heightMm()), x, y);
    }

    Font font(BaseFont base, float size, Color color) {
        return new Font(base, size, Font.NORMAL, color);
    }

    Font body() {
        return font(regular, BODY_SIZE, PINE);
    }

    static float mm(double millimetres) {
        return (float) (millimetres * 72 / 25.4);
    }

    /** Distance from the top of a line box to the baseline, as CSS places it: the half-leading above the ascent. */
    static float baselineOffset(BaseFont font, float size, float leading) {
        float ascent = font.getFontDescriptor(BaseFont.ASCENT, size);
        float descent = -font.getFontDescriptor(BaseFont.DESCENT, size);
        return (leading - ascent - descent) / 2 + ascent;
    }

    private static BaseFont load(ReportAssets.FontStyle style) throws IOException, DocumentException {
        BaseFont font = BaseFont.createFont(style.file(), BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true,
                ReportAssets.font(style), null);
        // OpenPDF writes a CIDSet by default, and for a subset it does not list every glyph of the embedded
        // program: PDF/A-2 rejects an incomplete CIDSet, and only PDF/A-1 requires one at all
        font.setIncludeCidSet(false);
        return font;
    }
}
