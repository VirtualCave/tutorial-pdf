package com.example.pdf.model;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartUtils;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.block.BlockBorder;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.chart.renderer.category.StandardBarPainter;
import org.jfree.chart.ui.RectangleInsets;
import org.jfree.data.category.DefaultCategoryDataset;

/** Draws the bar chart of the report once, as a PNG of about 290 dpi at its printed size. */
public final class ChartRenderer {

    /** Size in points at which the engines print the chart: the full text width of an A4 page. */
    public static final int WIDTH = 480;
    public static final int HEIGHT = 230;
    private static final int SCALE = 4;

    private static final Color PINE = new Color(0x123B2A);
    private static final Color CRIMSON = new Color(0xC62828);
    private static final Color GOLD = new Color(0xD4A017);
    private static final Color GRID = new Color(0xDCE3DD);
    private static final Map<ReportAssets.FontStyle, Font> FONTS = new EnumMap<>(ReportAssets.FontStyle.class);

    private ChartRenderer() {
    }

    public static byte[] revenueByRegion(List<RegionSales> regions, LocalDate quarterStart) {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        for (int m = 0; m < 3; m++) {
            LocalDate month = quarterStart.plusMonths(m);
            String series = month.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH);
            for (RegionSales region : regions) {
                BigDecimal amount = region.lines().stream()
                        .filter(line -> line.date().getMonth() == month.getMonth())
                        .map(SaleLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
                dataset.addValue(amount, series, region.region());
            }
        }
        JFreeChart chart = ChartFactory.createBarChart(null, null, null, dataset, PlotOrientation.VERTICAL,
                true, false, false);
        style(chart);

        BufferedImage image = new BufferedImage(WIDTH * SCALE, HEIGHT * SCALE, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.scale(SCALE, SCALE);
            chart.draw(g, new Rectangle2D.Double(0, 0, WIDTH, HEIGHT));
        } finally {
            g.dispose();
        }
        try {
            return ChartUtils.encodeAsPNG(image);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void style(JFreeChart chart) {
        Font font = font(ReportAssets.FontStyle.REGULAR, 9f);
        chart.setBackgroundPaint(Color.WHITE);
        chart.setPadding(new RectangleInsets(4, 4, 4, 4));
        chart.getLegend().setItemFont(font);
        chart.getLegend().setFrame(BlockBorder.NONE);

        CategoryPlot plot = chart.getCategoryPlot();
        plot.setBackgroundPaint(Color.WHITE);
        plot.setOutlineVisible(false);
        plot.setRangeGridlinePaint(GRID);
        plot.setRangeGridlineStroke(new BasicStroke(0.5f));
        plot.getDomainAxis().setTickLabelFont(font);
        plot.getDomainAxis().setTickLabelPaint(PINE);
        plot.getDomainAxis().setAxisLinePaint(PINE);

        NumberAxis range = (NumberAxis) plot.getRangeAxis();
        range.setTickLabelFont(font);
        range.setTickLabelPaint(PINE);
        range.setAxisLineVisible(false);
        range.setNumberFormatOverride(new DecimalFormat("€#,##0", DecimalFormatSymbols.getInstance(Locale.ROOT)));

        BarRenderer renderer = (BarRenderer) plot.getRenderer();
        renderer.setBarPainter(new StandardBarPainter());
        renderer.setShadowVisible(false);
        renderer.setItemMargin(0.05);
        // October, November and December: pine, gold and Christmas red
        renderer.setSeriesPaint(0, PINE);
        renderer.setSeriesPaint(1, GOLD);
        renderer.setSeriesPaint(2, CRIMSON);
    }

    /**
     * Created once: Font.createFont copies the font to a temporary file that only goes away when the JVM exits, and
     * every report renders a chart.
     */
    private static synchronized Font font(ReportAssets.FontStyle style, float size) {
        Font font = FONTS.get(style);
        if (font == null) {
            try {
                font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(ReportAssets.font(style)));
            } catch (FontFormatException | IOException e) {
                throw new IllegalStateException("cannot load " + style.file(), e);
            }
            FONTS.put(style, font);
        }
        return font.deriveFont(size);
    }
}
