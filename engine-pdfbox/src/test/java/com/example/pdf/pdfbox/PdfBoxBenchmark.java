package com.example.pdf.pdfbox;

import java.io.IOException;

import org.openjdk.jmh.annotations.Param;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.testkit.GeneratorBenchmark;

public class PdfBoxBenchmark extends GeneratorBenchmark {

    /** {@code jbang benchmark --engines pdfbox --variants DEFAULT,GSUB} compares both: GSUB is PDFBox's default. */
    @Param({"DEFAULT"})
    public String variant;

    @Override
    protected PdfGenerator createGenerator() throws IOException {
        return new PdfBoxGenerator("GSUB".equals(variant));
    }
}
