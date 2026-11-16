package com.example.pdf.chromium;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.testkit.PdfGeneratorDesignTest;

class ChromiumDesignTest extends PdfGeneratorDesignTest {

    @Override
    protected PdfGenerator createGenerator() {
        return new ChromiumGenerator();
    }

    /**
     * No PDF/A: Chromium has no PDF/A output. No PDF/UA: with the tagged option it builds a structure tree, but
     * leaves part of the content (backgrounds, margin boxes) neither tagged nor marked as artifact, and its link
     * annotations lack the alternate description the standard asks for.
     */
    @Override
    protected Standards expectedStandards() {
        return new Standards(null, false);
    }
}
