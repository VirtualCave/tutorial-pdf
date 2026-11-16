package com.example.pdf.model;

import java.math.BigDecimal;
import java.util.List;

/** The invoice lines of one region: a group of the detail table, closed by a subtotal row. */
public record RegionSales(String region, List<SaleLine> lines) {

    public BigDecimal subtotal() {
        return lines.stream().map(SaleLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public int units() {
        return lines.stream().mapToInt(SaleLine::units).sum();
    }
}
