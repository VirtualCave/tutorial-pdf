package com.example.pdf.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Font;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class ReportAssetsTest {

    /**
     * A character the font lacks does not fail the engine: OpenHTMLtoPDF, for one, prints {@code #} instead.
     * Checking the font against every text of the report catches it before any PDF is generated.
     */
    @Test
    void theFontCoversEveryCharacterOfTheReport() throws Exception {
        SalesReport report = SampleData.report();
        List<String> texts = new ArrayList<>(List.of(ReportText.header(), ReportText.DASHBOARD_TEXT, report.insight()));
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
}
