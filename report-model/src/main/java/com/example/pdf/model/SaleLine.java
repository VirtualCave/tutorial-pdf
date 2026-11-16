package com.example.pdf.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One invoice line of the detail table. */
public record SaleLine(String invoice, LocalDate date, String customer, String product, int units,
                       BigDecimal unitPrice) {

    public BigDecimal amount() {
        return unitPrice.multiply(BigDecimal.valueOf(units));
    }
}
