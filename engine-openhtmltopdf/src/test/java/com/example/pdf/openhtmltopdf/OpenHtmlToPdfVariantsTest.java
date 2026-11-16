package com.example.pdf.openhtmltopdf;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.example.pdf.testkit.Conformance;
import com.example.pdf.testkit.PdfFacts;
import com.example.pdf.testkit.Variants;

class OpenHtmlToPdfVariantsTest {

    @Test
    void pdfA2bKeepsTheDesignAndArchivingWithoutAccessibility() throws Exception {
        byte[] pdf = Variants.generateAndVerify(new OpenHtmlToPdfGenerator(OpenHtmlToPdfGenerator.Variant.PDFA_2B));

        PdfFacts facts = PdfFacts.read(pdf);
        Conformance.Report conformance = Conformance.check(pdf, facts.xmp());
        assertThat(conformance.pdfA()).isEqualTo("PDF/A-2B");
        assertThat(conformance.pdfAFailures()).isEmpty();
        assertThat(conformance.pdfUaValid()).isFalse();
    }
}
