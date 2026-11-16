package com.example.pdf.pdfbox;

import java.awt.Color;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.pdmodel.font.PDFont;

/**
 * Line breaking and justification. PDFBox writes a string where it is told; deciding where a line ends is the
 * caller's job.
 */
final class Paragraphs {

    enum Align { LEFT, RIGHT, CENTER, JUSTIFY }

    private Paragraphs() {
    }

    /** Greedy line breaking at spaces; a word longer than the width gets a line of its own. */
    static List<String> wrap(String text, PDFont font, float size, float width) throws IOException {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (Fonts.width(font, size, candidate) <= width || line.isEmpty()) {
                line.setLength(0);
                line.append(candidate);
            } else {
                lines.add(line.toString());
                line.setLength(0);
                line.append(word);
            }
        }
        if (!line.isEmpty()) {
            lines.add(line.toString());
        }
        return lines;
    }

    /**
     * Draws the text from {@code top} down and returns the height it took. The last line of a justified paragraph
     * stays left-aligned, as in CSS.
     */
    static float draw(Canvas canvas, String text, PDFont font, float size, float leading, Color color, float x,
                      float top, float width, Align align) throws IOException {
        List<String> lines = wrap(text, font, size, width);
        float baseline = top - Fonts.baselineOffset(font, size, leading);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            boolean last = i == lines.size() - 1;
            if (align == Align.JUSTIFY && !last) {
                justify(canvas, line, font, size, color, x, baseline, width);
            } else {
                float lineWidth = Fonts.width(font, size, line);
                float offset = switch (align) {
                    case RIGHT -> width - lineWidth;
                    case CENTER -> (width - lineWidth) / 2;
                    default -> 0;
                };
                canvas.text(line, font, size, color, x + offset, baseline);
            }
            baseline -= leading;
        }
        return lines.size() * leading;
    }

    static float height(String text, PDFont font, float size, float leading, float width) throws IOException {
        return wrap(text, font, size, width).size() * leading;
    }

    /**
     * Spreads the free space between the words. The word-spacing operator of PDF ({@code Tw}) only widens the
     * single-byte space character, so it has no effect with Type 0 fonts: each word is placed on its own.
     */
    private static void justify(Canvas canvas, String line, PDFont font, float size, Color color, float x,
                                float baseline, float width) throws IOException {
        String[] words = line.split(" ");
        float wordsWidth = 0;
        for (String word : words) {
            wordsWidth += Fonts.width(font, size, word);
        }
        float gap = words.length > 1 ? (width - wordsWidth) / (words.length - 1) : 0;
        float cursor = x;
        for (String word : words) {
            canvas.text(word, font, size, color, cursor, baseline);
            cursor += Fonts.width(font, size, word) + gap;
        }
    }
}
