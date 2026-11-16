package com.example.pdf.flyingsaucer;

import java.io.IOException;
import java.io.OutputStream;
import java.util.EnumMap;
import java.util.Map;

import org.openpdf.text.pdf.BaseFont;
import org.xhtmlrenderer.pdf.ITextRenderer;

import com.example.pdf.html.HtmlReport;
import com.example.pdf.model.PdfGenerator;
import com.example.pdf.model.ReportAssets;
import com.example.pdf.model.SalesReport;

/**
 * HTML and CSS to PDF with Flying Saucer, which lays out the XHTML and draws it with OpenPDF: the shared
 * template, the three fonts and the standards the library offers switched on.
 */
public final class FlyingSaucerGenerator implements PdfGenerator {

    /** How hard the content streams are compressed. */
    public enum Variant {
        /** Deflate level 9, the default of Flying Saucer: the smallest file. */
        DEFAULT,
        /** Deflate level 1: less work per page, a bigger file. */
        FAST_COMPRESSION
    }

    /** Parsed once: a font program is immutable, each document only records which glyphs it uses. */
    private final Map<ReportAssets.FontStyle, BaseFont> fonts = new EnumMap<>(ReportAssets.FontStyle.class);
    private final Variant variant;

    public FlyingSaucerGenerator() throws IOException {
        this(Variant.DEFAULT);
    }

    public FlyingSaucerGenerator(Variant variant) throws IOException {
        this.variant = variant;
        for (ReportAssets.FontStyle style : ReportAssets.FontStyle.values()) {
            // Identity-H writes every character as a glyph id, so Greek and Cyrillic work; EMBEDDED subsets the font
            fonts.put(style, BaseFont.createFont(resource(style), BaseFont.IDENTITY_H, BaseFont.EMBEDDED, false,
                    ReportAssets.font(style), null));
        }
    }

    /** The font resolver reads the weight and style of a font from this path: a file or a classpath resource. */
    private static String resource(ReportAssets.FontStyle style) {
        return ReportAssets.class.getPackageName().replace('.', '/') + "/fonts/" + style.file();
    }

    @Override
    public String name() {
        return "flying-saucer";
    }

    @Override
    public void generate(SalesReport report, OutputStream out) {
        String html = HtmlReport.render(report, HtmlReport.Fonts.REGISTERED_BY_ENGINE);

        ITextRenderer renderer = new ITextRenderer();
        // Without this the font family falls back to the 14 standard fonts: not embedded and WinAnsi only
        fonts.forEach((style, font) -> renderer.getFontResolver().addFont(font, resource(style), ReportAssets.FONT_FAMILY));
        // Images travel as data: URIs, so the document needs no base URI to resolve them
        renderer.setDocumentFromString(html);
        renderer.setTagged(true);
        if (variant == Variant.FAST_COMPRESSION) {
            renderer.setCompression(1);
        }
        // No setPdfAConformance(PDF_A_3B): OpenPDF then rejects any image with a soft mask (/SMask), although
        // PDF/A-2 and PDF/A-3 allow transparency, so the transparent logo makes createPDF fail
        renderer.layout();
        renderer.createPDF(out);
    }
}
