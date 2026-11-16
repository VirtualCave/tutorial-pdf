package com.example.pdf.itext;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.example.pdf.testkit.Conformance;
import com.example.pdf.testkit.PdfFacts;
import com.example.pdf.testkit.Variants;

class ITextVariantsTest {

    @Test
    void theUntaggedVariantKeepsTheDesignButLosesTheStandards() throws Exception {
        byte[] pdf = Variants.generateAndVerify(new ITextGenerator(ITextGenerator.Variant.UNTAGGED));

        PdfFacts facts = PdfFacts.read(pdf);
        assertThat(facts.tagged()).isFalse();
        Conformance.Report conformance = Conformance.check(pdf, facts.xmp());
        assertThat(conformance.pdfA()).isNull();
        assertThat(conformance.pdfUaValid()).isFalse();
    }
}
