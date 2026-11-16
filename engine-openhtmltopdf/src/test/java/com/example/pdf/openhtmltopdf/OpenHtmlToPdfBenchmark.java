package com.example.pdf.openhtmltopdf;

import java.io.IOException;

import org.openjdk.jmh.annotations.Param;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.testkit.GeneratorBenchmark;

public class OpenHtmlToPdfBenchmark extends GeneratorBenchmark {

    /** {@code jbang benchmark --engines openhtmltopdf --variants DEFAULT,PDFA_2B} compares both. */
    @Param({"DEFAULT"})
    public String variant;

    @Override
    protected PdfGenerator createGenerator() throws IOException {
        return new OpenHtmlToPdfGenerator(OpenHtmlToPdfGenerator.Variant.valueOf(variant));
    }
}
