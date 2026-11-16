package com.example.pdf.openpdf;

import static com.example.pdf.openpdf.Theme.mm;

import java.awt.Color;
import java.util.List;

import org.openpdf.text.Element;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;

/**
 * The row styles of the stylesheet on top of {@link PdfPTable}. The table itself repeats the header row on
 * every page ({@code setHeaderRows}) and moves a row that does not fit to the next page ({@code splitLate}).
 */
final class Tables {

    enum Style { HEADER, NORMAL, SHADE, GROUP, SUBTOTAL, GRAND }

    private static final float LINE_HEIGHT = 1.3f;

    private final Theme theme;
    private final boolean[] numeric;
    private final float size;
    private final float paddingX;
    private final PdfPTable table;

    Tables(Theme theme, float[] shares, boolean[] numeric, float size, float paddingX, List<String> header) {
        this.theme = theme;
        this.numeric = numeric;
        this.size = size;
        this.paddingX = paddingX;
        table = new PdfPTable(shares);
        table.setWidthPercentage(100);
        table.setHeaderRows(1);
        table.setSplitLate(true);
        row(Style.HEADER, header.toArray(String[]::new));
    }

    static Style shade(int index) {
        return index % 2 == 1 ? Style.SHADE : Style.NORMAL;
    }

    PdfPTable table() {
        return table;
    }

    void row(Style style, String... texts) {
        for (int i = 0; i < texts.length; i++) {
            table.addCell(cell(style, texts[i], i, null, false));
        }
    }

    /** A row of one cell across {@code span} columns: the region headers. */
    void spanning(Style style, String text, int span) {
        PdfPCell cell = cell(style, text, 0, null, false);
        cell.setColspan(span);
        table.addCell(cell);
    }

    /** Subtotal and grand total of the detail table: label over four columns, units, blank, amount. */
    void totalRow(Style style, String label, String units, String amount) {
        PdfPCell first = cell(style, label, 0, null, false);
        first.setColspan(4);
        table.addCell(first);
        table.addCell(cell(style, units, 4, null, false));
        table.addCell(cell(style, "", 5, null, false));
        table.addCell(cell(style, amount, 6, null, false));
    }

    PdfPCell cell(Style style, String text, int column, Color background, boolean bold) {
        boolean plain = style == Style.NORMAL || style == Style.SHADE;
        BaseFont font = bold || !plain ? theme.bold : theme.regular;
        Color color = style == Style.HEADER || style == Style.GRAND ? Theme.WHITE : Theme.NAVY;
        PdfPCell cell = new PdfPCell(new Phrase(text, theme.font(font, size, color)));
        cell.setLeading(size * LINE_HEIGHT, 0);
        cell.setPaddingLeft(paddingX);
        cell.setPaddingRight(paddingX);
        boolean tall = style == Style.HEADER || style == Style.GROUP;
        cell.setPaddingTop(tall ? mm(1.6) : mm(1.1));
        cell.setPaddingBottom(tall ? mm(1.6) : style == Style.SUBTOTAL ? mm(3) : mm(1.1));
        if (numeric[column]) {
            cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            cell.setNoWrap(true);
        }
        Color fill = background != null ? background : switch (style) {
            case HEADER -> Theme.NAVY;
            case SHADE -> Theme.SHADE;
            case GROUP -> Theme.GROUP;
            case GRAND -> Theme.MAGENTA;
            default -> null;
        };
        cell.setBackgroundColor(fill);
        cell.setBorder(Rectangle.NO_BORDER);
        if (plain) {
            cell.setBorder(Rectangle.BOTTOM);
            cell.setBorderWidthBottom(0.3f);
            cell.setBorderColorBottom(Theme.RULE);
        } else if (style == Style.SUBTOTAL) {
            cell.setBorder(Rectangle.TOP);
            cell.setBorderWidthTop(0.8f);
            cell.setBorderColorTop(Theme.NAVY);
        }
        return cell;
    }
}
