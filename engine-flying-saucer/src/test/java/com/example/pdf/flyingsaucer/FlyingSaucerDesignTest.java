package com.example.pdf.flyingsaucer;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.testkit.PdfGeneratorDesignTest;

class FlyingSaucerDesignTest extends PdfGeneratorDesignTest {

    @Override
    protected PdfGenerator createGenerator() throws Exception {
        return new FlyingSaucerGenerator();
    }

    /**
     * No PDF/A: Flying Saucer offers PDF/A-1B and PDF/A-3B, but OpenPDF refuses the transparent logo in either
     * mode. No PDF/UA either: the tagging covers headings, paragraphs and images, but leaves the links untagged and
     * without the alternate description the standard asks for.
     */
    @Override
    protected Standards expectedStandards() {
        return new Standards(null, false);
    }
}
