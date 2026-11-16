package com.example.pdf.openpdf;

import java.awt.Color;
import java.io.IOException;

import org.openpdf.text.DocumentException;
import org.openpdf.text.Font;
import org.openpdf.text.pdf.BaseFont;

import com.example.pdf.model.ReportAssets;

/** The design of the shared stylesheet in OpenPDF terms: colours, sizes in points and the three fonts. */
final class Theme {

    static final Color NAVY = new Color(0x0A1633);
    static final Color MAGENTA = new Color(0xC2185B);
    static final Color GREY_TEXT = new Color(0x5B6478);
    static final Color GREY_LINE = new Color(0x8A93A6);
    static final Color RULE = new Color(0xDDE1E8);
    static final Color SHADE = new Color(0xF4F5F8);
    static final Color GROUP = new Color(0xE3E6EE);
    static final Color PINK = new Color(0xFCEFF4);
    static final Color PINK_SHADE = new Color(0xF6DCE6);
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

    /**
     * Noto Sans as Identity-H fonts: Unicode text, only the used glyphs embedded. The {@code cached} flag keeps
     * the parsed font in a static cache, so the second document does not read the 600 KB files again.
     */
    Theme() throws IOException, DocumentException {
        regular = load(ReportAssets.FontStyle.REGULAR);
        bold = load(ReportAssets.FontStyle.BOLD);
        italic = load(ReportAssets.FontStyle.ITALIC);
    }

    Font font(BaseFont base, float size, Color color) {
        return new Font(base, size, Font.NORMAL, color);
    }

    Font body() {
        return font(regular, BODY_SIZE, NAVY);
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
