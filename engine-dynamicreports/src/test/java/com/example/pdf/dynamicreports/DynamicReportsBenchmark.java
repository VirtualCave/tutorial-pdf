package com.example.pdf.dynamicreports;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.testkit.GeneratorBenchmark;

public class DynamicReportsBenchmark extends GeneratorBenchmark {

    @Override
    protected PdfGenerator createGenerator() {
        return new DynamicReportsGenerator();
    }
}
