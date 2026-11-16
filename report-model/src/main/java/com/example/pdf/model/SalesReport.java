package com.example.pdf.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Everything the quarterly sales report shows. Texts that do not depend on the data live in {@link ReportText}.
 *
 * @param quarter  the period, for example {@code Q3 2026}
 * @param summary  the paragraphs of the executive summary
 * @param insight  the text of the highlighted box that closes the executive summary
 * @param months   the twelve column labels of the product matrix
 * @param chartPng the bar chart, rendered once so that every engine embeds the same image
 */
public record SalesReport(String quarter, List<Kpi> kpis, List<String> summary, String insight,
                          List<RegionSales> regions, List<String> months, List<ProductMonthRow> matrix,
                          byte[] chartPng) {

    public BigDecimal grandTotal() {
        return regions.stream().map(RegionSales::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public int lineCount() {
        return regions.stream().mapToInt(r -> r.lines().size()).sum();
    }

    public int units() {
        return regions.stream().mapToInt(RegionSales::units).sum();
    }

    /** The bottom row of the product matrix. */
    public List<BigDecimal> monthTotals() {
        List<BigDecimal> totals = new ArrayList<>();
        for (int month = 0; month < months.size(); month++) {
            int index = month;
            totals.add(matrix.stream().map(row -> row.amounts().get(index)).reduce(BigDecimal.ZERO, BigDecimal::add));
        }
        return totals;
    }

    public BigDecimal matrixTotal() {
        return matrix.stream().map(ProductMonthRow::total).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
