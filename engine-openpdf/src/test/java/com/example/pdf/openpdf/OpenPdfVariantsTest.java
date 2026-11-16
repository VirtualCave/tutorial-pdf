package com.example.pdf.openpdf;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import org.junit.jupiter.api.Test;

import com.example.pdf.testkit.Conformance;
import com.example.pdf.testkit.PdfFacts;
import com.example.pdf.testkit.Variants;

class OpenPdfVariantsTest {

    @Test
    void fullCompressionKeepsTheDesignAndPdfAWithASmallerFile() throws Exception {
        byte[] standard = Variants.generateAndVerify(new OpenPdfGenerator(OpenPdfGenerator.Variant.DEFAULT));
        byte[] compressed = Variants.generateAndVerify(new OpenPdfGenerator(OpenPdfGenerator.Variant.FULL_COMPRESSION));

        System.out.printf(Locale.ROOT, "OpenPDF file size: %d KB by default, %d KB with full compression%n",
                standard.length / 1024, compressed.length / 1024);
        assertThat(compressed.length).isLessThan(standard.length);
        Conformance.Report conformance = Conformance.check(compressed, PdfFacts.read(compressed).xmp());
        assertThat(conformance.pdfA()).isEqualTo("PDF/A-2U");
        assertThat(conformance.pdfAFailures()).isEmpty();
    }
}
