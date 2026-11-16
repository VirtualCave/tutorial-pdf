package com.example.pdf.openhtmltopdf;

import java.io.IOException;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.testkit.PdfGeneratorDesignTest;

class OpenHtmlToPdfDesignTest extends PdfGeneratorDesignTest {

    @Override
    protected PdfGenerator createGenerator() throws IOException {
        return new OpenHtmlToPdfGenerator();
    }

    @Override
    protected Standards expectedStandards() {
        return new Standards("PDF/A-2A", true);
    }
}
