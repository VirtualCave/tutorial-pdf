package com.example.pdf.openpdf;

import org.openjdk.jmh.annotations.Param;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.testkit.GeneratorBenchmark;

public class OpenPdfBenchmark extends GeneratorBenchmark {

    /** {@code jbang benchmark --engines openpdf --variants DEFAULT,FULL_COMPRESSION} compares both. */
    @Param({"DEFAULT"})
    public String variant;

    @Override
    protected PdfGenerator createGenerator() {
        return new OpenPdfGenerator(OpenPdfGenerator.Variant.valueOf(variant));
    }
}
