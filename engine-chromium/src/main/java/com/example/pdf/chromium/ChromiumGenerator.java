package com.example.pdf.chromium;

import java.io.IOException;
import java.io.OutputStream;
import java.util.LinkedHashMap;
import java.util.Map;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.text.PDFTextStripper;

import com.example.pdf.html.HtmlReport;
import com.example.pdf.model.PdfGenerator;
import com.example.pdf.model.ReportText;
import com.example.pdf.model.SalesReport;
import com.example.pdf.model.Section;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;

/**
 * HTML and CSS to PDF with headless Chromium, driven by Playwright: the browser's own print engine, with every
 * modern CSS feature, and the same template as the Java HTML engines.
 *
 * <p>Two things the browser does not do are added around it. The contents page needs the page of each section,
 * and Chromium does not implement {@code target-counter()}: the document is printed once, PDFBox finds the
 * pages, a script writes them into the page, and the document is printed again. Chromium also writes only the
 * title into the document information, so PDFBox adds the author, subject and keywords.
 */
public final class ChromiumGenerator implements PdfGenerator {

    /** How the first print, the one that only counts pages, is made. */
    public enum Variant {
        /** Both prints with tags, outline and backgrounds. */
        DEFAULT,
        /** The first print without tags, outline or backgrounds: none of them moves a page break. */
        LIGHT_FIRST_PASS
    }

    private final Playwright playwright;
    private final Browser browser;
    private final Variant variant;

    public ChromiumGenerator() {
        this(Variant.DEFAULT);
    }

    /** Starting the browser takes a large share of the first document: keep one and reuse it. */
    public ChromiumGenerator(Variant variant) {
        this.variant = variant;
        playwright = Playwright.create();
        try {
            browser = playwright.chromium().launch();
        } catch (RuntimeException e) {
            // Without a browser the Playwright driver process would keep running
            playwright.close();
            throw e;
        }
    }

    @Override
    public String name() {
        return "chromium";
    }

    @Override
    public void generate(SalesReport report, OutputStream out) throws IOException {
        // The browser cannot load fonts registered in Java: the HTML carries them as @font-face data URIs
        String html = HtmlReport.render(report, HtmlReport.Fonts.EMBEDDED_IN_HTML);
        try (Page page = browser.newPage()) {
            page.setContent(html);
            page.evaluate("document.fonts.ready");
            Map<Section, Integer> sectionPages = sectionPages(print(page, variant == Variant.DEFAULT));
            sectionPages.forEach((section, number) -> page.evaluate(
                    "([href, number]) => document.querySelector(`.toc-page[href='${href}']`).textContent = number",
                    new Object[] {"#" + section.id(), String.valueOf(number)}));
            completeMetadata(print(page, true), report, out);
        }
    }

    private static byte[] print(Page page, boolean complete) {
        // preferCSSPageSize applies the @page rules: A4, margins, the named cover and landscape pages
        return page.pdf(new Page.PdfOptions()
                .setPreferCSSPageSize(true)
                .setPrintBackground(complete)
                .setTagged(complete)
                .setOutline(complete));
    }

    /** The first page, after the contents, on which each section heading appears. */
    private static Map<Section, Integer> sectionPages(byte[] pdf) throws IOException {
        Map<Section, Integer> pages = new LinkedHashMap<>();
        try (PDDocument document = Loader.loadPDF(pdf)) {
            PDFTextStripper stripper = new PDFTextStripper();
            for (int page = 3; page <= document.getNumberOfPages(); page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String text = stripper.getText(document);
                for (Section section : Section.values()) {
                    if (!pages.containsKey(section) && text.contains(section.heading())) {
                        pages.put(section, page);
                    }
                }
            }
        }
        // A heading that is not found (a template change, a heading split across lines) would leave its
        // contents entry empty: fail instead of printing a wrong contents page
        if (pages.size() != Section.values().length) {
            throw new IllegalStateException("section headings not found after the contents page: " + pages.keySet());
        }
        return pages;
    }

    private static void completeMetadata(byte[] pdf, SalesReport report, OutputStream out) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            PDDocumentInformation info = document.getDocumentInformation();
            info.setTitle(ReportText.documentTitle(report));
            info.setAuthor(ReportText.AUTHOR);
            info.setSubject(ReportText.TITLE + " - " + ReportText.SUBTITLE);
            info.setKeywords(ReportText.KEYWORDS);
            if (document.getDocumentCatalog().getLanguage() == null) {
                document.getDocumentCatalog().setLanguage(ReportText.LANGUAGE);
            }
            document.save(out);
        }
    }

    @Override
    public void close() {
        try {
            browser.close();
        } finally {
            playwright.close();
        }
    }
}
