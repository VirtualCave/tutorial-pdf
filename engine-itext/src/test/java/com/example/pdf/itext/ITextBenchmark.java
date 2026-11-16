package com.example.pdf.itext;

import org.openjdk.jmh.annotations.Param;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.testkit.GeneratorBenchmark;

public class ITextBenchmark extends GeneratorBenchmark {

    /** {@code jbang benchmark --engines itext --variants DEFAULT,UNTAGGED} compares both. */
    @Param({"DEFAULT"})
    public String variant;

    @Override
    protected PdfGenerator createGenerator() {
        return new ITextGenerator(ITextGenerator.Variant.valueOf(variant));
    }
}
