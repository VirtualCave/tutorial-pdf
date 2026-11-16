package com.example.pdf.dynamicreports;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.testkit.PdfGeneratorDesignTest;

class DynamicReportsDesignTest extends PdfGeneratorDesignTest {

    @Override
    protected PdfGenerator createGenerator() {
        return new DynamicReportsGenerator();
    }

    /**
     * Neither standard. DynamicReports offers PDF/A-1 only, and the file it writes with that option declares
     * PDF/A-1A but fails veraPDF (invalid XMP metadata, links without the print flag), so the option stays off.
     * The PDF is tagged, but JasperReports 6 does not tag everything PDF/UA requires.
     */
    @Override
    protected Standards expectedStandards() {
        return new Standards(null, false);
    }
}
