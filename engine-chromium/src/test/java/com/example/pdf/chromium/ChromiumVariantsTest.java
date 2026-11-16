package com.example.pdf.chromium;

import org.junit.jupiter.api.Test;

import com.example.pdf.testkit.Variants;

class ChromiumVariantsTest {

    /** The first print only counts pages: tags, outline and backgrounds do not move a page break. */
    @Test
    void aLightFirstPassKeepsTheDesign() throws Exception {
        Variants.generateAndVerify(new ChromiumGenerator(ChromiumGenerator.Variant.LIGHT_FIRST_PASS));
    }
}
