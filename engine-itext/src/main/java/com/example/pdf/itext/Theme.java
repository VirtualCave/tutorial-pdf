package com.example.pdf.itext;

import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;

import com.example.pdf.model.ReportAssets;
import com.example.pdf.model.ReportAssets.FontStyle;
import com.itextpdf.io.font.FontProgram;
import com.itextpdf.io.font.FontProgramFactory;
import com.itextpdf.io.font.PdfEncodings;
import com.itextpdf.kernel.colors.Color;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;

/** The design of the shared stylesheet in iText terms: colours, sizes in points and the fonts of one document. */
final class Theme {

    static final Color NAVY = rgb(0x0A1633);
    static final Color MAGENTA = rgb(0xC2185B);
    static final Color GREY_TEXT = rgb(0x5B6478);
    static final Color GREY_LINE = rgb(0x8A93A6);
    static final Color RULE = rgb(0xDDE1E8);
    static final Color SHADE = rgb(0xF4F5F8);
    static final Color GROUP = rgb(0xE3E6EE);
    static final Color PINK = rgb(0xFCEFF4);
    static final Color PINK_SHADE = rgb(0xF6DCE6);
    static final Color GREEN = rgb(0x1B7F4C);
    static final Color RED = rgb(0xB3261E);
    static final Color WHITE = rgb(0xFFFFFF);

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

    /**
     * The parsed font files, shared by every document. A {@link PdfFont} belongs to one document, but the
     * {@link FontProgram} behind it does not, so the 600 KB files are read once.
     */
    private static final Map<FontStyle, FontProgram> PROGRAMS = new EnumMap<>(FontStyle.class);

    final PdfFont regular;
    final PdfFont bold;
    final PdfFont italic;

    Theme() throws IOException {
        regular = font(FontStyle.REGULAR);
        bold = font(FontStyle.BOLD);
        italic = font(FontStyle.ITALIC);
    }

    static float mm(double millimetres) {
        return (float) (millimetres * 72 / 25.4);
    }

    /** Identity-H: Unicode text, and only the glyphs used are embedded (PDF/A forbids fonts that are not). */
    private static PdfFont font(FontStyle style) throws IOException {
        FontProgram program;
        synchronized (PROGRAMS) {
            program = PROGRAMS.get(style);
            if (program == null) {
                program = FontProgramFactory.createFont(ReportAssets.font(style));
                PROGRAMS.put(style, program);
            }
        }
        return PdfFontFactory.createFont(program, PdfEncodings.IDENTITY_H,
                PdfFontFactory.EmbeddingStrategy.FORCE_EMBEDDED);
    }

    private static Color rgb(int hex) {
        return new DeviceRgb(hex >> 16 & 0xFF, hex >> 8 & 0xFF, hex & 0xFF);
    }
}
