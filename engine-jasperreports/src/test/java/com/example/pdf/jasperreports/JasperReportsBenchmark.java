package com.example.pdf.jasperreports;

import org.openjdk.jmh.annotations.Param;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.testkit.GeneratorBenchmark;

public class JasperReportsBenchmark extends GeneratorBenchmark {

    /** {@code jbang benchmark --engines jasperreports --variants DEFAULT,PRECOMPILED} compares both. */
    @Param({"DEFAULT"})
    public String variant;

    @Override
    protected PdfGenerator createGenerator() throws Exception {
        return new JasperReportsGenerator(JasperReportsGenerator.Variant.valueOf(variant));
    }
}
