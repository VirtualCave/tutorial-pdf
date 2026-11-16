package com.example.pdf.openpdf;

import java.awt.Color;

import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPCellEvent;
import org.openpdf.text.pdf.PdfPTable;

/**
 * Paints a cell as a rounded box with a coloured border on one side: the KPI cards (top border) and the insight
 * box (left border). Table cells only have square borders, so the shape is drawn under the cell's content.
 */
final class RoundedBox implements PdfPCellEvent {

    enum Side { TOP, LEFT }

    private final Color background;
    private final Color border;
    private final Side side;
    private final float borderWidth;
    private final float radius;

    RoundedBox(Color background, Color border, Side side, float borderWidth, float radius) {
        this.background = background;
        this.border = border;
        this.side = side;
        this.borderWidth = borderWidth;
        this.radius = radius;
    }

    @Override
    public void cellLayout(PdfPCell cell, Rectangle position, PdfContentByte[] canvases) {
        PdfContentByte canvas = canvases[PdfPTable.BACKGROUNDCANVAS];
        float x = position.getLeft();
        float y = position.getBottom();
        float width = position.getWidth();
        float height = position.getHeight();

        canvas.saveState();
        canvas.setColorFill(background);
        canvas.roundRectangle(x, y, width, height, radius);
        canvas.fill();
        // The border is the same rounded shape clipped to a strip: a second shape on top would leave a fringe
        if (side == Side.TOP) {
            canvas.rectangle(x, y + height - borderWidth, width, borderWidth);
        } else {
            canvas.rectangle(x, y, borderWidth, height);
        }
        canvas.clip();
        canvas.newPath();
        canvas.setColorFill(border);
        canvas.roundRectangle(x, y, width, height, radius);
        canvas.fill();
        canvas.restoreState();
    }
}
