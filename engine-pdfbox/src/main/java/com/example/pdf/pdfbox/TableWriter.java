package com.example.pdf.pdfbox;

import static com.example.pdf.pdfbox.Theme.mm;

import java.awt.Color;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.pdmodel.font.PDFont;

/**
 * Tables that flow across pages: column widths, wrapped cells, row styles, and the header row drawn again at the
 * top of every page the table continues on. A row is never split between two pages.
 */
final class TableWriter {

    /** @param share fraction of the table width */
    record Column(float share, boolean numeric) {
    }

    enum Style { HEADER, NORMAL, SHADE, GROUP, SUBTOTAL, GRAND }

    /** @param background a colour for this cell only, or null to use the row's */
    record Cell(String text, int span, Color background, boolean bold) {

        static Cell of(String text) {
            return new Cell(text, 1, null, false);
        }

        static Cell spanning(String text, int span) {
            return new Cell(text, span, null, false);
        }
    }

    record Row(Style style, List<Cell> cells) {
    }

    private static final float LINE_HEIGHT = 1.3f;

    private final Canvas canvas;
    private final List<Column> columns;
    private final float size;
    private final float paddingX;
    private final Row header;

    TableWriter(Canvas canvas, List<Column> columns, float size, float paddingX, Row header) {
        this.canvas = canvas;
        this.columns = columns;
        this.size = size;
        this.paddingX = paddingX;
        this.header = header;
    }

    void start() throws IOException {
        canvas.ensureSpace(height(header) * 2);
        draw(header);
    }

    void add(Row row) throws IOException {
        // A group header alone at the bottom of a page says nothing: keep it with at least one row of its group
        float needed = row.style() == Style.GROUP ? height(row) * 2 : height(row);
        if (canvas.ensureSpace(needed)) {
            draw(header);
        }
        draw(row);
    }

    private void draw(Row row) throws IOException {
        float height = height(row);
        float top = canvas.y();
        float bottom = top - height;
        float x = canvas.left();
        float tableWidth = canvas.width();
        Color rowBackground = background(row.style());
        if (rowBackground != null) {
            canvas.fill(rowBackground, x, bottom, tableWidth, height);
        }

        int column = 0;
        for (Cell cell : row.cells()) {
            float cellWidth = width(column, cell.span()) * tableWidth;
            if (cell.background() != null) {
                canvas.fill(cell.background(), x, bottom, cellWidth, height);
            }
            boolean numeric = cell.span() == 1 && columns.get(column).numeric();
            Paragraphs.draw(canvas, cell.text(), font(row, cell), size, size * LINE_HEIGHT, textColor(row.style()),
                    x + paddingX, top - paddingTop(row.style()), cellWidth - 2 * paddingX,
                    numeric ? Paragraphs.Align.RIGHT : Paragraphs.Align.LEFT);
            x += cellWidth;
            column += cell.span();
        }

        switch (row.style()) {
            case NORMAL, SHADE -> canvas.line(Theme.RULE, 0.3f, canvas.left(), bottom, canvas.left() + tableWidth, bottom);
            case SUBTOTAL -> canvas.line(Theme.NAVY, 0.8f, canvas.left(), top, canvas.left() + tableWidth, top);
            default -> {
            }
        }
        canvas.moveDown(height);
    }

    private float height(Row row) throws IOException {
        float tableWidth = canvas.width();
        int lines = 1;
        int column = 0;
        for (Cell cell : row.cells()) {
            float textWidth = width(column, cell.span()) * tableWidth - 2 * paddingX;
            lines = Math.max(lines, Paragraphs.wrap(cell.text(), font(row, cell), size, textWidth).size());
            column += cell.span();
        }
        return lines * size * LINE_HEIGHT + paddingTop(row.style()) + paddingBottom(row.style());
    }

    private PDFont font(Row row, Cell cell) {
        boolean plainRow = row.style() == Style.NORMAL || row.style() == Style.SHADE;
        return cell.bold() || !plainRow ? canvas.fonts.bold() : canvas.fonts.regular();
    }

    private float width(int column, int span) {
        float share = 0;
        for (int i = column; i < column + span; i++) {
            share += columns.get(i).share();
        }
        return share;
    }

    private static float paddingTop(Style style) {
        return style == Style.HEADER || style == Style.GROUP ? mm(1.6) : mm(1.1);
    }

    private static float paddingBottom(Style style) {
        return switch (style) {
            case HEADER, GROUP -> mm(1.6);
            case SUBTOTAL -> mm(3);
            default -> mm(1.1);
        };
    }

    private static Color background(Style style) {
        return switch (style) {
            case HEADER -> Theme.NAVY;
            case SHADE -> Theme.SHADE;
            case GROUP -> Theme.GROUP;
            case GRAND -> Theme.MAGENTA;
            default -> null;
        };
    }

    private static Color textColor(Style style) {
        return style == Style.HEADER || style == Style.GRAND ? Theme.WHITE : Theme.NAVY;
    }

    /** Builds a row from plain texts, one per column. */
    static Row row(Style style, String... texts) {
        List<Cell> cells = new ArrayList<>();
        for (String text : texts) {
            cells.add(Cell.of(text));
        }
        return new Row(style, cells);
    }
}
