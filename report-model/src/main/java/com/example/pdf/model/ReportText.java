package com.example.pdf.model;

import java.util.List;

/** The fixed texts of the report. Every engine prints them as they are, so the design tests can find them. */
public final class ReportText {

    public static final String COMPANY = "Lumen Components S.L.";
    public static final String TITLE = "Quarterly Sales Report";
    public static final String SUBTITLE = "Iberian market";
    public static final String AUTHOR = "Sales Analytics Team";
    public static final String PREPARED_BY = "Prepared by the " + AUTHOR;
    public static final String CONFIDENTIAL = "Confidential - internal use only";
    public static final String CONTENTS = "Contents";
    public static final String LANGUAGE = "en-GB";
    public static final String KEYWORDS = "sales, quarterly report, regions, invoices";
    public static final String LOGO_ALT = "Lumen Components logo";

    public static final String CHART_CAPTION = "Figure 1. Revenue by region and month.";
    public static final String CHART_ALT = "Bar chart of the revenue of each region in each month of the quarter.";
    public static final String REGIONS_INTRO = "Each region adds the invoices of the customers it serves. "
            + "The share is the region's revenue divided by the revenue of the quarter.";
    public static final String DETAIL_INTRO = "Every invoice of the quarter, grouped by region and ordered by date. "
            + "Each group ends with its subtotal and the table ends with the grand total.";
    public static final String MATRIX_INTRO = "Revenue of each product in the last twelve months, in whole euros. "
            + "The last three columns are the quarter of this report.";

    public static final String INSIGHT_TITLE = "Key insight";

    public static final List<String> NOTES = List.of(
            "Revenue is the invoiced amount before VAT. Each invoice belongs to the region of its customer, and "
                    + "customers keep the spelling of their registered names, so the report needs a font that "
                    + "covers the Latin, Greek and Cyrillic scripts.",
            "Typography check: “double quotes”, ‘single quotes’, an en dash in 10–20, "
                    + "an em dash — an ellipsis… ± 2 %, 3 × 4, 7 ‰, ½ and ¾, "
                    + "2.5 mm² and 25 °C.");

    public static final List<String> NOTE_BULLETS = List.of(
            "Source: the invoicing ledger of the ERP, closed on the first working day after the quarter.",
            "Amounts in euros rounded to cents; the product matrix rounds them to whole euros.",
            "Comparisons with the previous quarter use the same customer base.");

    public static final String DASHBOARD_TEXT = "Open the live sales dashboard";
    public static final String DASHBOARD_URL = "https://example.com/sales/q3-2026";

    public static final List<String> DETAIL_COLUMNS =
            List.of("Invoice", "Date", "Customer", "Product", "Units", "Unit price", "Amount");
    public static final List<String> REGION_COLUMNS = List.of("Region", "Invoices", "Units", "Revenue", "Share");
    public static final String MATRIX_PRODUCT_COLUMN = "Product";
    public static final String TOTAL_COLUMN = "Total";
    public static final String GRAND_TOTAL = "Grand total";

    private ReportText() {
    }

    /** {@code Page 3 of 12}: the footer every engine prints on each page but the cover. */
    public static String pageOf(int page, int pages) {
        return "Page " + page + " of " + pages;
    }

    /** {@code Subtotal North} */
    public static String subtotal(String region) {
        return "Subtotal " + region;
    }

    /** {@code North - 24 invoices}: the header row of a region group. */
    public static String regionHeader(RegionSales region) {
        int invoices = region.lines().size();
        return region.region() + " - " + invoices + (invoices == 1 ? " invoice" : " invoices");
    }

    /** The left part of the page header. */
    public static String header() {
        return COMPANY + " · " + TITLE;
    }

    /** The document title stored in the PDF metadata. */
    public static String documentTitle(SalesReport report) {
        return TITLE + " " + report.quarter();
    }
}
