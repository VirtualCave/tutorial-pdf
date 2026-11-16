package com.example.pdf.fop;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.example.pdf.testkit.Conformance;
import com.example.pdf.testkit.PdfFacts;
import com.example.pdf.testkit.Variants;

class FopVariantsTest {

    /** Latin, Greek and Cyrillic text needs no complex-script shaping: the report and its standards stay the same. */
    @Test
    void withoutComplexScriptsTheReportKeepsItsDesignAndStandards() throws Exception {
        byte[] pdf = Variants.generateAndVerify(new FopGenerator(FopGenerator.Variant.NO_COMPLEX_SCRIPTS));

        Conformance.Report conformance = Conformance.check(pdf, PdfFacts.read(pdf).xmp());
        assertThat(conformance.pdfA()).isEqualTo("PDF/A-2A");
        assertThat(conformance.pdfAFailures()).isEmpty();
        assertThat(conformance.pdfUaFailures()).isEmpty();
    }
}
