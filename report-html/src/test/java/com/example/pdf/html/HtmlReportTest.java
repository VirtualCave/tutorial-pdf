package com.example.pdf.html;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

import com.example.pdf.model.Formats;
import com.example.pdf.model.ReportText;
import com.example.pdf.model.SalesReport;
import com.example.pdf.model.SampleData;

class HtmlReportTest {

    private final SalesReport report = SampleData.report();

    @Test
    void producesWellFormedXhtml() throws Exception {
        String html = HtmlReport.render(report, HtmlReport.Fonts.REGISTERED_BY_ENGINE);

        // Flying Saucer and OpenHTMLtoPDF parse the document as XML: a single unclosed tag would stop them
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        Document document = factory.newDocumentBuilder()
                .parse(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)));

        // One body per region in the detail table, plus its grand total, the regions table and the matrix
        assertThat(document.getElementsByTagName("tbody").getLength()).isEqualTo(report.regions().size() + 3);
        assertThat(document.getElementsByTagName("img").getLength()).as("logo and chart; the garland is a background").isEqualTo(2);
    }

    @Test
    void containsEveryInvoiceAndTheGrandTotal() {
        String html = HtmlReport.render(report, HtmlReport.Fonts.REGISTERED_BY_ENGINE);

        // Customer names carry Spanish, Polish, Greek and Cyrillic letters: they must survive the template as they are
        report.regions().forEach(r -> r.lines().forEach(line -> assertThat(html).contains(line.invoice(), line.customer())));
        assertThat(html).contains(Formats.money(report.grandTotal()));
        assertThat(html).doesNotContain("@font-face");
    }

    @Test
    void writesThePageHeaderTextsIntoTheStylesheet() {
        String html = HtmlReport.render(report, HtmlReport.Fonts.REGISTERED_BY_ENGINE);

        assertThat(html).contains("content: \"" + ReportText.header() + "\";", "content: \"Q4 2026\";",
                "content: \"" + ReportText.CONFIDENTIAL + "\";");
    }

    @Test
    void embedsTheFontsOnlyWhenAsked() {
        String html = HtmlReport.render(report, HtmlReport.Fonts.EMBEDDED_IN_HTML);

        assertThat(html).contains("@font-face", "font-weight: 700", "font-style: italic", "data:font/ttf;base64,");
    }
}
