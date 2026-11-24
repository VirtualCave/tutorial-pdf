package com.example.pdf.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

class SampleDataTest {

    @Test
    void sameLineCountGivesTheSameReport() {
        SalesReport first = SampleData.report(200);
        SalesReport second = SampleData.report(200);

        assertThat(first.regions()).isEqualTo(second.regions());
        assertThat(first.summary()).isEqualTo(second.summary());
        assertThat(first.chartPng()).isEqualTo(second.chartPng());
    }

    @Test
    void everyRegionAppearsInOrderAndTheLinesAddUp() {
        SalesReport report = SampleData.report();

        assertThat(report.regions()).extracting(RegionSales::region).containsExactlyElementsOf(SampleData.REGIONS);
        assertThat(report.lineCount()).isEqualTo(SampleData.DEFAULT_LINES);
        assertThat(report.grandTotal()).isEqualTo(report.regions().stream()
                .flatMap(r -> r.lines().stream()).map(SaleLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    @Test
    void invoicesAreUniqueAndFollowTheDateWithinEachRegion() {
        SalesReport report = SampleData.report(1_000);

        List<String> invoices = report.regions().stream().flatMap(r -> r.lines().stream()).map(SaleLine::invoice).toList();
        assertThat(invoices).doesNotHaveDuplicates().allMatch(i -> i.matches("INV-26-\\d{5}"));
        for (RegionSales region : report.regions()) {
            assertThat(region.lines()).extracting(SaleLine::date).isSorted();
            assertThat(region.lines()).extracting(SaleLine::invoice).isSorted();
            assertThat(region.lines()).extracting(SaleLine::date)
                    .allMatch(d -> !d.isBefore(LocalDate.of(2026, 10, 1)) && !d.isAfter(LocalDate.of(2026, 12, 31)));
        }
    }

    @Test
    void theLastThreeMatrixColumnsAreTheQuarterOfTheInvoices() {
        SalesReport report = SampleData.report();

        BigDecimal quarterInMatrix = report.monthTotals().subList(9, 12).stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(quarterInMatrix).isEqualByComparingTo(report.grandTotal());
        assertThat(report.months()).hasSize(12).startsWith("Jan 26").endsWith("Dec 26");
    }

    @Test
    void theSummaryQuotesTheTotals() {
        SalesReport report = SampleData.report();

        assertThat(report.summary().getFirst()).contains(Formats.money(report.grandTotal()), "100 invoices");
        assertThat(report.kpis()).extracting(Kpi::label)
                .containsExactly("Revenue", "Invoices", "Average invoice", "Units sold");
    }

    @Test
    void rejectsReportsWithoutALinePerRegion() {
        assertThatThrownBy(() -> SampleData.report(3)).isInstanceOf(IllegalArgumentException.class);
        // Five lines are enough for five regions only if the random customers fall one in each
        assertThatThrownBy(() -> SampleData.report(5)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("without invoices");
    }
}
