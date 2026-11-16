package com.example.pdf.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;

import org.junit.jupiter.api.Test;

class FormatsTest {

    @Test
    void formatsTheSameWayWhateverTheDefaultLocale() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.of("es", "ES"));

            assertThat(Formats.money(new BigDecimal("1234567.891"))).isEqualTo("€1,234,567.89");
            assertThat(Formats.wholeMoney(new BigDecimal("1234.5"))).isEqualTo("€1,235");
            assertThat(Formats.number(12345)).isEqualTo("12,345");
            assertThat(Formats.date(LocalDate.of(2026, 7, 4))).isEqualTo("04 Jul 2026");
            assertThat(Formats.change(0.084)).isEqualTo("+8.4 %");
            assertThat(Formats.change(-0.02)).isEqualTo("-2.0 %");
            assertThat(Formats.share(new BigDecimal("1"), new BigDecimal("8"))).isEqualTo("12.5 %");
        } finally {
            Locale.setDefault(previous);
        }
    }
}
