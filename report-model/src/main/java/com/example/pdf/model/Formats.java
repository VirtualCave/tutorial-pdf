package com.example.pdf.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Formats every number and date of the report. All engines call it, so the same value reads the same in every
 * PDF and the design tests can look for it, whatever the locale of the machine.
 */
public final class Formats {

    private static final DecimalFormatSymbols SYMBOLS = DecimalFormatSymbols.getInstance(Locale.ROOT);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    private Formats() {
    }

    /** {@code €1,234.56}, rounded half up like {@link #wholeMoney(BigDecimal)}, not half even as DecimalFormat does. */
    public static String money(BigDecimal amount) {
        DecimalFormat format = new DecimalFormat("€#,##0.00", SYMBOLS);
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(amount);
    }

    /** {@code €1,235}, for the dense cells of the product matrix. */
    public static String wholeMoney(BigDecimal amount) {
        return new DecimalFormat("€#,##0", SYMBOLS).format(amount.setScale(0, RoundingMode.HALF_UP));
    }

    /** {@code 1,234} */
    public static String number(long value) {
        return new DecimalFormat("#,##0", SYMBOLS).format(value);
    }

    /** {@code 14 Jul 2026} */
    public static String date(LocalDate date) {
        return DATE.format(date);
    }

    /** {@code +8.4 %} or {@code -2.0 %} */
    public static String change(double ratio) {
        return new DecimalFormat("+0.0 %;-0.0 %", SYMBOLS).format(ratio);
    }

    /** {@code 23.5 %} */
    public static String share(BigDecimal part, BigDecimal total) {
        double ratio = total.signum() == 0 ? 0 : part.doubleValue() / total.doubleValue();
        return new DecimalFormat("0.0 %", SYMBOLS).format(ratio);
    }
}
