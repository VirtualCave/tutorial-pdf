package com.example.pdf.pdfbox;

import java.io.IOException;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.testkit.PdfGeneratorDesignTest;

class PdfBoxDesignTest extends PdfGeneratorDesignTest {

    @Override
    protected PdfGenerator createGenerator() throws IOException {
        return new PdfBoxGenerator();
    }

    /** PDF/A-2U takes metadata and an output intent; PDF/UA would take a hand-built structure tree. */
    @Override
    protected Standards expectedStandards() {
        return new Standards("PDF/A-2U", false);
    }
}
