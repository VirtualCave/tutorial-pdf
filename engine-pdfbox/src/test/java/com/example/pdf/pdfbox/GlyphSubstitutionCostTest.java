package com.example.pdf.pdfbox;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.lang.management.ManagementFactory;
import java.util.Locale;

import org.junit.jupiter.api.Test;

import com.example.pdf.model.SalesReport;
import com.example.pdf.model.SampleData;
import com.sun.management.ThreadMXBean;

/**
 * PDFBox 3 applies the OpenType substitutions of a font (GSUB) to every string it writes, and its implementation
 * builds regular expressions each time. Measured in bytes allocated per document, which unlike time does not
 * depend on the load of the machine.
 */
class GlyphSubstitutionCostTest {

    private static final ThreadMXBean THREAD = (ThreadMXBean) ManagementFactory.getThreadMXBean();

    @Test
    void glyphSubstitutionMultipliesTheMemoryOfEachDocument() throws Exception {
        SalesReport report = SampleData.report();

        long with = allocatedPerDocument(new PdfBoxGenerator(true), report);
        long without = allocatedPerDocument(new PdfBoxGenerator(false), report);

        System.out.printf(Locale.ROOT, "Allocated per document: %d MB with GSUB, %d MB without%n",
                with / 1024 / 1024, without / 1024 / 1024);
        assertThat(with).isGreaterThan(5 * without);
    }

    /** The third document of a generator: the first ones also load classes and fill caches. */
    private static long allocatedPerDocument(PdfBoxGenerator generator, SalesReport report) throws Exception {
        try (generator) {
            long before = 0;
            for (int i = 0; i < 3; i++) {
                before = THREAD.getCurrentThreadAllocatedBytes();
                generator.generate(report, new ByteArrayOutputStream());
            }
            return THREAD.getCurrentThreadAllocatedBytes() - before;
        }
    }
}
