package com.example.pdf.pdfbox;

import java.awt.Color;

/** The design of the shared stylesheet translated to points and colours: PDFBox has no notion of CSS. */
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
    static final float BODY_LEADING = BODY_SIZE * 1.45f;
    static final float PARAGRAPH_GAP = mm(3);
    static final float H2_SIZE = 17;
    static final float TABLE_SIZE = 8;
    static final float MATRIX_SIZE = 7;
    static final float MARGIN_TEXT_SIZE = 7.5f;

    private Theme() {
    }

    static float mm(double millimetres) {
        return (float) (millimetres * 72 / 25.4);
    }
}
