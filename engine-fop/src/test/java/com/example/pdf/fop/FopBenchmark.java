package com.example.pdf.fop;

import org.openjdk.jmh.annotations.Param;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.testkit.GeneratorBenchmark;

public class FopBenchmark extends GeneratorBenchmark {

    /** {@code jbang benchmark --engines fop --variants DEFAULT,NO_COMPLEX_SCRIPTS} compares both. */
    @Param({"DEFAULT"})
    public String variant;

    @Override
    protected PdfGenerator createGenerator() throws Exception {
        return new FopGenerator(FopGenerator.Variant.valueOf(variant));
    }
}
