package com.example.pdf.model;

import java.math.BigDecimal;
import java.util.List;

/** One row of the landscape matrix: the revenue of a product in each of the last twelve months. */
public record ProductMonthRow(String product, List<BigDecimal> amounts) {

    public BigDecimal total() {
        return amounts.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
