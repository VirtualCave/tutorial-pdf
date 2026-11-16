package com.example.pdf.itext;

import static com.example.pdf.itext.Theme.mm;

import java.util.List;

import com.itextpdf.kernel.colors.Color;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.layout.borders.Border;
import com.itextpdf.layout.borders.SolidBorder;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;

/**
 * The row styles of the stylesheet on top of iText's {@link Table}. Header cells are repeated on every page by
 * the table itself, and tagged as TH so that a screen reader can name the column of each value.
 */
final class Tables {

    enum Style { HEADER, NORMAL, SHADE, GROUP, SUBTOTAL, GRAND }

    private static final float LINE_HEIGHT = 1.3f;

    private final Theme theme;
    private final boolean[] numeric;
    private final float size;
    private final float paddingX;
    private final Table table;

    Tables(Theme theme, float[] shares, boolean[] numeric, float size, float paddingX, List<String> header) {
        this.theme = theme;
        this.numeric = numeric;
        this.size = size;
        this.paddingX = paddingX;
        table = new Table(UnitValue.createPercentArray(shares)).useAllAvailableWidth();
        for (int i = 0; i < header.size(); i++) {
            table.addHeaderCell(cell(Style.HEADER, header.get(i), i, null, false));
        }
    }

    static Style shade(int index) {
        return index % 2 == 1 ? Style.SHADE : Style.NORMAL;
    }

    Table table() {
        return table;
    }

    void row(Style style, String... texts) {
        for (int i = 0; i < texts.length; i++) {
            table.addCell(cell(style, texts[i], i, null, false));
        }
    }

    /** A row of one cell across {@code span} columns: the region headers. */
    void spanning(Style style, String text, int span) {
        table.addCell(cell(style, text, 0, null, false, span));
    }

    /** Subtotal and grand total of the detail table: label over four columns, units, blank, amount. */
    void totalRow(Style style, String label, String units, String amount) {
        table.addCell(cell(style, label, 0, null, false, 4));
        table.addCell(cell(style, units, 4, null, false));
        table.addCell(cell(style, "", 5, null, false));
        table.addCell(cell(style, amount, 6, null, false));
    }

    Cell cell(Style style, String text, int column, Color background, boolean bold) {
        return cell(style, text, column, background, bold, 1);
    }

    private Cell cell(Style style, String text, int column, Color background, boolean bold, int span) {
        boolean plain = style == Style.NORMAL || style == Style.SHADE;
        PdfFont font = bold || !plain ? theme.bold : theme.regular;
        Color color = style == Style.HEADER || style == Style.GRAND ? Theme.WHITE : Theme.NAVY;
        Cell cell = new Cell(1, span).setKeepTogether(true);
        // An empty paragraph leaves the cell out of the structure tree, and PDF/UA then counts a row with a
        // missing column; an empty cell is still tagged as TD
        if (!text.isEmpty()) {
            cell.add(new Paragraph(text).setFont(font).setFontSize(size).setFontColor(color)
                    .setFixedLeading(size * LINE_HEIGHT).setMargin(0));
        }
        cell.setPaddingLeft(paddingX).setPaddingRight(paddingX);
        boolean tall = style == Style.HEADER || style == Style.GROUP;
        cell.setPaddingTop(tall ? mm(1.6) : mm(1.1));
        cell.setPaddingBottom(tall ? mm(1.6) : style == Style.SUBTOTAL ? mm(3) : mm(1.1));
        if (span == 1 && numeric[column]) {
            cell.setTextAlignment(TextAlignment.RIGHT);
        }
        Color fill = background != null ? background : switch (style) {
            case HEADER -> Theme.NAVY;
            case SHADE -> Theme.SHADE;
            case GROUP -> Theme.GROUP;
            case GRAND -> Theme.MAGENTA;
            default -> null;
        };
        if (fill != null) {
            cell.setBackgroundColor(fill);
        }
        cell.setBorder(Border.NO_BORDER);
        if (plain) {
            cell.setBorderBottom(new SolidBorder(Theme.RULE, 0.3f));
        } else if (style == Style.SUBTOTAL) {
            cell.setBorderTop(new SolidBorder(Theme.NAVY, 0.8f));
        }
        return cell;
    }
}
