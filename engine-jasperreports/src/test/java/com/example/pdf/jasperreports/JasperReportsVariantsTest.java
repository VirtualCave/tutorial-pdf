package com.example.pdf.jasperreports;

import org.junit.jupiter.api.Test;

import com.example.pdf.testkit.Variants;

class JasperReportsVariantsTest {

    /** The .jasper files come from jasperreports-maven-plugin, run in the process-classes phase of this build. */
    @Test
    void precompiledTemplatesGiveTheSameReport() throws Exception {
        Variants.generateAndVerify(new JasperReportsGenerator(JasperReportsGenerator.Variant.PRECOMPILED));
    }
}
