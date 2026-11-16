package com.example.pdf.testkit;

import java.io.ByteArrayOutputStream;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.model.SalesReport;
import com.example.pdf.model.SampleData;

/**
 * Checks for the alternative configurations an engine module offers to its benchmark: a faster or smaller
 * variant is only worth measuring if it still produces the same report.
 */
public final class Variants {

    private Variants() {
    }

    /** The reference report from {@code generator}, which is closed afterwards, checked against the design contract. */
    public static byte[] generateAndVerify(PdfGenerator generator) throws Exception {
        SalesReport report = SampleData.report();
        try (generator) {
            ByteArrayOutputStream out = new ByteArrayOutputStream(512 * 1024);
            generator.generate(report, out);
            byte[] pdf = out.toByteArray();
            DesignContract.verify(PdfFacts.read(pdf), report);
            return pdf;
        }
    }
}
