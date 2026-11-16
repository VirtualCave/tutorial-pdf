package com.example.pdf.testkit;

import java.io.ByteArrayOutputStream;
import java.util.concurrent.TimeUnit;

import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.model.SalesReport;
import com.example.pdf.model.SampleData;

/**
 * The JMH benchmarks, the same for every engine: an engine module extends this class and only says how to create
 * its generator. JMH generates the harness for the subclass, inherited benchmark methods included.
 *
 * <p>One fork per run: {@code jbang benchmark} repeats each run in a fresh JVM and reports the median.
 *
 * <ul>
 *   <li>{@link #warm()}: time per document once the JVM has compiled the hot code and the generator is reused,
 *       the steady state of a server.</li>
 *   <li>{@link #coldStart()}: the first document of a fresh JVM, generator creation included: class loading,
 *       template compilation, browser start. What a command-line tool or a serverless function pays.</li>
 * </ul>
 */
@State(Scope.Benchmark)
@Fork(value = 1, jvmArgsAppend = "-Djava.awt.headless=true")
@OutputTimeUnit(TimeUnit.MILLISECONDS)
public abstract class GeneratorBenchmark {

    /** Lines of the detail table: the reference document, then ten and fifty times more. */
    @Param({"100", "1000", "5000"})
    public int lines;

    private SalesReport report;
    private PdfGenerator generator;

    protected abstract PdfGenerator createGenerator() throws Exception;

    /** Builds only the data: creating the generator here would load the engine before {@link #coldStart()}. */
    @Setup
    public void setUp() {
        report = SampleData.report(lines);
    }

    @TearDown
    public void tearDown() throws Exception {
        if (generator != null) {
            generator.close();
        }
    }

    @Benchmark
    @BenchmarkMode(Mode.AverageTime)
    @Warmup(iterations = 3, time = 2)
    @Measurement(iterations = 5, time = 2)
    public byte[] warm() throws Exception {
        if (generator == null) {
            // First call of the warm-up iterations: never measured
            generator = createGenerator();
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream(512 * 1024);
        generator.generate(report, out);
        return out.toByteArray();
    }

    @Benchmark
    @BenchmarkMode(Mode.SingleShotTime)
    @Warmup(iterations = 0)
    @Measurement(iterations = 1)
    @Fork(value = 3, jvmArgsAppend = "-Djava.awt.headless=true")
    public byte[] coldStart() throws Exception {
        try (PdfGenerator fresh = createGenerator()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream(512 * 1024);
            fresh.generate(report, out);
            return out.toByteArray();
        }
    }
}
