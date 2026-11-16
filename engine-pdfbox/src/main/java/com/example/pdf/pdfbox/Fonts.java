package com.example.pdf.pdfbox;

import java.io.Closeable;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;

import org.apache.fontbox.ttf.TTFParser;
import org.apache.fontbox.ttf.TrueTypeFont;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

import com.example.pdf.model.ReportAssets;
import com.example.pdf.model.ReportAssets.FontStyle;

/**
 * Noto Sans loaded as Type 0 fonts: Unicode text (Greek and Cyrillic included) and only the glyphs used are
 * embedded. The 14 standard fonts of PDF only cover WinAnsi and are not embedded, which PDF/A forbids.
 */
record Fonts(PDFont regular, PDFont bold, PDFont italic) {

    /**
     * The font files parsed once and reused by every document, instead of parsing the whole TrueType file again
     * for each one. A parsed font reads from its buffer while subsetting, so it must not be shared between threads.
     */
    static final class Parsed implements Closeable {

        private final Map<FontStyle, TrueTypeFont> fonts = new EnumMap<>(FontStyle.class);

        /**
         * @param glyphSubstitution whether to apply the OpenType substitutions of the font (GSUB: ligatures and
         *                          the shaping of complex scripts). PDFBox 3 applies them on every
         *                          {@code showText} through regular expressions, which multiplies the memory
         *                          and time of a text-heavy document. Latin, Greek and Cyrillic text renders
         *                          correctly without them; Arabic or Indic text would not.
         */
        Parsed(boolean glyphSubstitution) throws IOException {
            for (FontStyle style : FontStyle.values()) {
                TrueTypeFont font = new TTFParser().parse(new RandomAccessReadBuffer(ReportAssets.font(style)));
                font.setEnableGsub(glyphSubstitution);
                fonts.put(style, font);
            }
        }

        @Override
        public void close() throws IOException {
            for (TrueTypeFont font : fonts.values()) {
                font.close();
            }
        }
    }

    static Fonts load(PDDocument document, Parsed parsed) throws IOException {
        return new Fonts(load(document, parsed, FontStyle.REGULAR), load(document, parsed, FontStyle.BOLD),
                load(document, parsed, FontStyle.ITALIC));
    }

    private static PDFont load(PDDocument document, Parsed parsed, FontStyle style) throws IOException {
        return PDType0Font.load(document, parsed.fonts.get(style), true);
    }

    /** Width of {@code text} in points. */
    static float width(PDFont font, float size, String text) throws IOException {
        return font.getStringWidth(text) / 1000 * size;
    }

    /**
     * Distance from the top of a line box to the baseline, as CSS places it: the half-leading above the ascent.
     */
    static float baselineOffset(PDFont font, float size, float leading) {
        float ascent = font.getFontDescriptor().getAscent() / 1000 * size;
        float descent = -font.getFontDescriptor().getDescent() / 1000 * size;
        return (leading - ascent - descent) / 2 + ascent;
    }
}
