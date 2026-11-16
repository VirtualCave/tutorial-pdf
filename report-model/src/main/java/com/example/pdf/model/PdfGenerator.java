package com.example.pdf.model;

import java.io.OutputStream;

/**
 * One way of turning the report into a PDF. Each engine module implements it once; the design tests and the
 * benchmarks only see this interface.
 *
 * <p>An instance may keep expensive state between calls (a compiled template, a running browser), so callers
 * create it once, reuse it and close it at the end.
 */
public interface PdfGenerator extends AutoCloseable {

    /** Short identifier, used in file names and result tables: {@code openhtmltopdf}. */
    String name();

    void generate(SalesReport report, OutputStream out) throws Exception;

    @Override
    default void close() throws Exception {
    }
}
