package com.example.pdf.testkit;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.model.SalesReport;
import com.example.pdf.model.SampleData;

/**
 * The design tests, the same for every engine. An engine module extends this class, says how to create its
 * generator and which standards it is expected to meet, and inherits every check.
 *
 * <p>The generated files stay in {@code target/}: {@code report.pdf}, the pages that differ from the approved
 * snapshots and {@code design-report.properties}, a summary the benchmark script adds to its results.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class PdfGeneratorDesignTest {

    /**
     * What the engine's output is expected to pass.
     *
     * @param pdfA  the PDF/A flavour the engine declares and passes, for example {@code PDF/A-2U}; null for none
     * @param pdfUa whether the engine produces a document that passes PDF/UA-1
     */
    public record Standards(String pdfA, boolean pdfUa) {
    }

    private final SalesReport report = SampleData.report();
    private PdfGenerator generator;
    private byte[] pdf;
    private PdfFacts facts;

    protected abstract PdfGenerator createGenerator() throws Exception;

    protected abstract Standards expectedStandards();

    @BeforeAll
    void generateTheReferenceDocument() throws Exception {
        generator = createGenerator();
        pdf = generate(report);
        facts = PdfFacts.read(pdf);
        Files.createDirectories(Path.of("target"));
        Files.write(Path.of("target", "report.pdf"), pdf);
    }

    @AfterAll
    void closeTheGenerator() throws Exception {
        if (generator != null) {
            generator.close();
        }
    }

    @Test
    void followsTheDesignContract() {
        DesignContract.verify(facts, report);
    }

    @Test
    void keepsEveryLineOfALargeReport() throws Exception {
        SalesReport large = SampleData.report(1_000);

        DesignContract.verifyLargeReport(PdfFacts.read(generate(large)), large);
    }

    @Test
    void looksLikeTheApprovedSnapshots() throws Exception {
        VisualSnapshots.assertMatchesApproved(pdf, Path.of("src", "test", "resources", "snapshots"),
                Path.of("target", "snapshots"));
    }

    @Test
    void meetsTheExpectedStandards() throws Exception {
        Conformance.Report conformance = Conformance.check(pdf, facts.xmp());
        writeSummary(conformance);
        Standards expected = expectedStandards();

        assertThat(conformance.pdfA()).as("declared PDF/A flavour").isEqualTo(expected.pdfA());
        if (expected.pdfA() != null) {
            assertThat(conformance.pdfAFailures()).as("failed %s rules", expected.pdfA()).isEmpty();
        }
        if (expected.pdfUa()) {
            assertThat(conformance.pdfUa()).as("declares PDF/UA-1").isTrue();
            assertThat(conformance.pdfUaFailures()).as("failed PDF/UA-1 rules").isEmpty();
        } else {
            assertThat(conformance.pdfUaValid()).as("passes PDF/UA-1 although the test expects it not to").isFalse();
        }
    }

    private byte[] generate(SalesReport source) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream(512 * 1024);
        generator.generate(source, out);
        return out.toByteArray();
    }

    private void writeSummary(Conformance.Report conformance) throws Exception {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("engine", generator.name());
        summary.put("pages", facts.pageCount());
        summary.put("bytes", facts.size());
        summary.put("fonts", String.join(" ", facts.fonts()));
        summary.put("images", facts.images());
        summary.put("tagged", facts.tagged());
        summary.put("pdfA", conformance.pdfA() == null ? "none" : conformance.pdfA());
        summary.put("pdfAValid", conformance.pdfAValid());
        summary.put("pdfAFailedRules", conformance.pdfAFailures().size());
        summary.put("pdfUa", conformance.pdfUa());
        summary.put("pdfUaValid", conformance.pdfUaValid());
        summary.put("pdfUaFailedRules", conformance.pdfUaFailures().size());
        summary.put("pdfUaTopFailures", String.join(" | ", conformance.pdfUaFailures().stream().limit(3).toList()));
        String text = summary.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining("\n", "", "\n"));
        Files.writeString(Path.of("target", "design-report.properties"), text, StandardCharsets.UTF_8);
    }
}
