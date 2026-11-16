package com.example.pdf.flyingsaucer;

import org.openjdk.jmh.annotations.Param;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.testkit.GeneratorBenchmark;

public class FlyingSaucerBenchmark extends GeneratorBenchmark {

    /** {@code jbang benchmark --engines flying-saucer --variants DEFAULT,FAST_COMPRESSION} compares both. */
    @Param({"DEFAULT"})
    public String variant;

    @Override
    protected PdfGenerator createGenerator() throws Exception {
        return new FlyingSaucerGenerator(FlyingSaucerGenerator.Variant.valueOf(variant));
    }
}
