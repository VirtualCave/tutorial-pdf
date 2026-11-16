package com.example.pdf.itext;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.testkit.PdfGeneratorDesignTest;

class ITextDesignTest extends PdfGeneratorDesignTest {

    @Override
    protected PdfGenerator createGenerator() {
        return new ITextGenerator();
    }

    /**
     * PDF/A-2A comes from {@code PdfADocument}, which also checks the rules while writing; PDF/UA-1 from the tags
     * the layout API adds once the document is tagged, plus artifacts, alternative texts and link descriptions.
     */
    @Override
    protected Standards expectedStandards() {
        return new Standards("PDF/A-2A", true);
    }
}
