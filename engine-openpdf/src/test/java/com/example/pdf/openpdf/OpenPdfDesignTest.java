package com.example.pdf.openpdf;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.testkit.PdfGeneratorDesignTest;

class OpenPdfDesignTest extends PdfGeneratorDesignTest {

    @Override
    protected PdfGenerator createGenerator() {
        return new OpenPdfGenerator();
    }

    /** PDF/A-2U is one setting of the writer; the document API does not tag content, so PDF/UA is out of reach. */
    @Override
    protected Standards expectedStandards() {
        return new Standards("PDF/A-2U", false);
    }
}
