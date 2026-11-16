package com.example.pdf.openhtmltopdf;

import java.awt.color.ColorSpace;
import java.awt.color.ICC_Profile;
import java.io.IOException;
import java.io.OutputStream;
import java.util.EnumMap;
import java.util.Map;

import org.apache.fontbox.ttf.TTFParser;
import org.apache.fontbox.ttf.TrueTypeFont;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

import com.example.pdf.html.HtmlReport;
import com.example.pdf.model.PdfGenerator;
import com.example.pdf.model.ReportAssets;
import com.example.pdf.model.SalesReport;
import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PDFontSupplier;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder.PdfAConformance;

/** HTML and CSS to PDF with OpenHTMLtoPDF: the shared template, three fonts and the standards switched on. */
public final class OpenHtmlToPdfGenerator implements PdfGenerator {

    /** PDF/A requires an output intent with an ICC profile; the JDK ships the sRGB one. */
    private static final byte[] SRGB = ICC_Profile.getInstance(ColorSpace.CS_sRGB).getData();

    /** Which standards the document meets. */
    public enum Variant {
        /** PDF/A-2A and PDF/UA-1: a tagged, accessible document. */
        DEFAULT,
        /** PDF/A-2B only: archivable but untagged, to measure what accessibility costs. */
        PDFA_2B
    }

    private final Map<ReportAssets.FontStyle, TrueTypeFont> fonts = new EnumMap<>(ReportAssets.FontStyle.class);
    private final Variant variant;

    public OpenHtmlToPdfGenerator() throws IOException {
        this(Variant.DEFAULT);
    }

    /**
     * Parses the fonts once, with OpenType glyph substitution (GSUB) switched off. OpenHTMLtoPDF writes text
     * through PDFBox, which applies GSUB to every string with regular expressions: registering the font files
     * as streams parses them again for every document and keeps GSUB on. Not thread-safe: the parsed fonts are
     * shared by the documents of one instance.
     */
    public OpenHtmlToPdfGenerator(Variant variant) throws IOException {
        this.variant = variant;
        for (ReportAssets.FontStyle style : ReportAssets.FontStyle.values()) {
            TrueTypeFont font = new TTFParser().parse(new RandomAccessReadBuffer(ReportAssets.font(style)));
            font.setEnableGsub(false);
            fonts.put(style, font);
        }
    }

    @Override
    public String name() {
        return "openhtmltopdf";
    }

    @Override
    public void generate(SalesReport report, OutputStream out) throws IOException {
        String html = HtmlReport.render(report, HtmlReport.Fonts.REGISTERED_BY_ENGINE);

        // The fonts are loaded into this document, so the builder renders into it instead of creating its own
        try (PDDocument document = new PDDocument()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.usePDDocument(document);
            // Images travel as data: URIs, so the document needs no base URI to resolve them
            builder.withHtmlContent(html, null);
            registerFonts(builder, document);
            if (variant == Variant.PDFA_2B) {
                builder.usePdfAConformance(PdfAConformance.PDFA_2_B);
            } else {
                // Tagged PDF with the structure of the HTML (headings, tables, lists) plus PDF/A archiving
                builder.usePdfUaAccessibility(true);
                builder.usePdfAConformance(PdfAConformance.PDFA_2_A);
            }
            builder.useColorProfile(SRGB);
            builder.toStream(out);
            builder.run();
        }
    }

    /** Without this, the PDF falls back to the 14 standard fonts: not embedded, and without Greek or Cyrillic. */
    private void registerFonts(PdfRendererBuilder builder, PDDocument document) throws IOException {
        for (ReportAssets.FontStyle style : ReportAssets.FontStyle.values()) {
            int weight = style == ReportAssets.FontStyle.BOLD ? 700 : 400;
            FontStyle fontStyle = style == ReportAssets.FontStyle.ITALIC ? FontStyle.ITALIC : FontStyle.NORMAL;
            PDType0Font font = PDType0Font.load(document, fonts.get(style), true);
            builder.useFont(new PDFontSupplier(font), ReportAssets.FONT_FAMILY, weight, fontStyle, true);
        }
    }

    @Override
    public void close() throws IOException {
        for (TrueTypeFont font : fonts.values()) {
            font.close();
        }
    }
}
