package com.example.pdf.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.awt.Font;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ReportAssetsTest {

    /**
     * A character the font lacks does not fail the engine: OpenHTMLtoPDF, for one, prints {@code #} instead.
     * Checking the font against every text of the report catches it before any PDF is generated.
     */
    @Test
    void theFontCoversEveryCharacterOfTheReport() throws Exception {
        SalesReport report = SampleData.report();
        List<String> texts = new ArrayList<>(List.of(ReportText.header(), ReportText.DASHBOARD_TEXT, report.insight(),
                ReportText.GREETING));
        texts.addAll(ReportText.NOTES);
        texts.addAll(ReportText.NOTE_BULLETS);
        texts.addAll(report.summary());
        report.regions().forEach(r -> r.lines().forEach(l -> texts.add(l.customer() + l.product())));
        report.kpis().forEach(k -> texts.add(k.value() + k.change()));

        for (ReportAssets.FontStyle style : ReportAssets.FontStyle.values()) {
            Font font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(ReportAssets.font(style)));
            List<String> missing = texts.stream().flatMapToInt(String::codePoints).distinct()
                    .filter(cp -> !font.canDisplay(cp)).mapToObj(cp -> String.format("U+%04X", cp)).toList();
            assertThat(missing).as("characters missing in %s", style.file()).isEmpty();
        }
    }

    @Test
    void theLogoIsAPng() {
        assertThat(ReportAssets.logoPng()).startsWith(0x89, 'P', 'N', 'G');
    }

    /**
     * PDF/A-1 and the PDF/A checker of OpenPDF reject transparency, so every decoration is opaque; each one has the
     * proportions of the size it is printed at, and enough pixels to print sharp.
     */
    @ParameterizedTest
    @EnumSource(ReportAssets.Decoration.class)
    void decorationsAreOpaquePngsOfTheirPrintedProportions(ReportAssets.Decoration decoration) throws Exception {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(decoration.png()));
        assertThat(image.getColorModel().hasAlpha()).as("alpha channel").isFalse();
        double dpi = image.getWidth() / (decoration.widthMm() / 25.4);
        assertThat(dpi).as("resolution").isGreaterThanOrEqualTo(199);
        assertThat((double) image.getWidth() / image.getHeight()).as("aspect ratio")
                .isCloseTo((double) decoration.widthMm() / decoration.heightMm(), within(0.02));
    }
}
