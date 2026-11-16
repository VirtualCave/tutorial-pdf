package com.example.pdf.chromium;

import org.openjdk.jmh.annotations.Param;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.testkit.GeneratorBenchmark;

public class ChromiumBenchmark extends GeneratorBenchmark {

    /** {@code jbang benchmark --engines chromium --variants DEFAULT,LIGHT_FIRST_PASS} compares both. */
    @Param({"DEFAULT"})
    public String variant;

    @Override
    protected PdfGenerator createGenerator() {
        return new ChromiumGenerator(ChromiumGenerator.Variant.valueOf(variant));
    }
}
