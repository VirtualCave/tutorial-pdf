package com.example.pdf.testkit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.imageio.ImageIO;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;

/**
 * Visual regression: each page rendered to an image and compared with the image a person approved. Text checks
 * cannot see a table that overflows the page or a white title on a white band; a picture does.
 *
 * <p>Run the build with {@code -Dsnapshots.update=true} to approve the current rendering.
 */
public final class VisualSnapshots {

    /** Enough detail to see a moved column, small enough to keep the approved images light. */
    public static final float DPI = 50;
    /** A pixel counts as different when a colour channel moves more than this (0-255): anti-aliasing stays below. */
    private static final int CHANNEL_TOLERANCE = 48;
    /** A page fails when more than this share of its pixels differ. */
    private static final double MAX_DIFFERENT_PIXELS = 0.005;

    private VisualSnapshots() {
    }

    public static List<BufferedImage> render(byte[] pdf, float dpi) {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            PDFRenderer renderer = new PDFRenderer(document);
            List<BufferedImage> pages = new ArrayList<>();
            for (int i = 0; i < document.getNumberOfPages(); i++) {
                pages.add(renderer.renderImageWithDPI(i, dpi, ImageType.RGB));
            }
            return pages;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Compares the pages with {@code page-NN.png} in {@code approvedDir}. Differences are written to
     * {@code actualDir} as {@code page-NN.png} (what the engine produced) and {@code page-NN-diff.png} (in red).
     */
    public static void assertMatchesApproved(byte[] pdf, Path approvedDir, Path actualDir) throws IOException {
        List<BufferedImage> pages = render(pdf, DPI);
        if (Boolean.getBoolean("snapshots.update") || !Files.isDirectory(approvedDir)) {
            boolean firstTime = !Files.isDirectory(approvedDir);
            write(pages, approvedDir);
            if (firstTime && !Boolean.getBoolean("snapshots.update")) {
                fail("No approved snapshots yet: wrote %d pages to %s. Review them and run the tests again.",
                        pages.size(), approvedDir.toAbsolutePath());
            }
            return;
        }
        List<Path> approved;
        try (var files = Files.list(approvedDir)) {
            approved = files.filter(p -> p.getFileName().toString().matches("page-\\d+\\.png")).sorted().toList();
        }
        assertThat(pages).as("pages compared with %s", approvedDir).hasSize(approved.size());

        List<String> failures = new ArrayList<>();
        for (int i = 0; i < pages.size(); i++) {
            BufferedImage expected = ImageIO.read(approved.get(i).toFile());
            BufferedImage actual = pages.get(i);
            if (expected.getWidth() != actual.getWidth() || expected.getHeight() != actual.getHeight()) {
                failures.add("page %d changed size".formatted(i + 1));
                continue;
            }
            BufferedImage diff = new BufferedImage(actual.getWidth(), actual.getHeight(), BufferedImage.TYPE_INT_RGB);
            long different = 0;
            for (int y = 0; y < actual.getHeight(); y++) {
                for (int x = 0; x < actual.getWidth(); x++) {
                    int a = actual.getRGB(x, y);
                    int e = expected.getRGB(x, y);
                    boolean changed = channelDelta(a, e) > CHANNEL_TOLERANCE;
                    different += changed ? 1 : 0;
                    diff.setRGB(x, y, changed ? 0xFF0000 : (a & 0xFEFEFE) >> 1 | 0x808080);
                }
            }
            double share = (double) different / (actual.getWidth() * actual.getHeight());
            if (share > MAX_DIFFERENT_PIXELS) {
                Files.createDirectories(actualDir);
                ImageIO.write(actual, "png", actualDir.resolve(fileName(i)).toFile());
                ImageIO.write(diff, "png", actualDir.resolve(fileName(i).replace(".png", "-diff.png")).toFile());
                failures.add(String.format(Locale.ROOT, "page %d: %.2f %% of the pixels differ", i + 1, share * 100));
            }
        }
        if (!failures.isEmpty()) {
            fail("The rendering moved away from the approved snapshots in %s (differences in %s): %s",
                    approvedDir, actualDir.toAbsolutePath(), failures);
        }
    }

    private static int channelDelta(int a, int b) {
        int red = Math.abs((a >> 16 & 0xFF) - (b >> 16 & 0xFF));
        int green = Math.abs((a >> 8 & 0xFF) - (b >> 8 & 0xFF));
        int blue = Math.abs((a & 0xFF) - (b & 0xFF));
        return Math.max(red, Math.max(green, blue));
    }

    private static void write(List<BufferedImage> pages, Path dir) throws IOException {
        Files.createDirectories(dir);
        try (var old = Files.list(dir)) {
            for (Path file : old.filter(p -> p.getFileName().toString().endsWith(".png")).toList()) {
                Files.delete(file);
            }
        }
        for (int i = 0; i < pages.size(); i++) {
            ImageIO.write(pages.get(i), "png", dir.resolve(fileName(i)).toFile());
        }
    }

    private static String fileName(int page) {
        return String.format(Locale.ROOT, "page-%02d.png", page + 1);
    }
}
