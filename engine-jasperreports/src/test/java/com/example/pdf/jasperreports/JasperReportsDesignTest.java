package com.example.pdf.jasperreports;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.testkit.PdfGeneratorDesignTest;

class JasperReportsDesignTest extends PdfGeneratorDesignTest {

    @Override
    protected PdfGenerator createGenerator() throws Exception {
        return new JasperReportsGenerator();
    }

    /**
     * PDF/A-2U, without PDF/UA: JasperReports 7 Community cannot write a tagged PDF (its default tagger refuses
     * it), and both PDF/UA and PDF/A level A require one.
     */
    @Override
    protected Standards expectedStandards() {
        return new Standards("PDF/A-2U", false);
    }
}
