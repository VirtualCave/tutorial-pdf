package com.example.pdf.fop;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.testkit.PdfGeneratorDesignTest;

class FopDesignTest extends PdfGeneratorDesignTest {

    @Override
    protected PdfGenerator createGenerator() throws Exception {
        return new FopGenerator();
    }

    /**
     * Both standards come from configuration: with accessibility on, FOP turns the FO structure (blocks with a role,
     * tables, lists, links with alternative text) into the structure tree, and its PDF/A and PDF/UA modes add the
     * output intent and the identification. The metadata must come as XMP in the FO document: set through the user
     * agent, the title is written in a form both validators reject.
     */
    @Override
    protected Standards expectedStandards() {
        return new Standards("PDF/A-2A", true);
    }
}
