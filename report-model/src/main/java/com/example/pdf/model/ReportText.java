package com.example.pdf.model;

import java.util.List;

/** The fixed texts of the report. Every engine prints them as they are, so the design tests can find them. */
public final class ReportText {

    public static final String COMPANY = "North Star Decorations S.L.";
    public static final String TITLE = "Christmas Sales Report";
    public static final String SUBTITLE = "Iberian market";
    public static final String AUTHOR = "Sales Analytics Team";
    public static final String PREPARED_BY = "Prepared by the " + AUTHOR;
    public static final String CONFIDENTIAL = "Confidential - internal use only";
    /** The seasonal wish at the foot of the cover. */
    public static final String GREETING = "Merry Christmas and a happy 2027!";
    public static final String CONTENTS = "Contents";
    public static final String LANGUAGE = "en-GB";
    public static final String KEYWORDS = "christmas, sales, campaign, regions, invoices";
    public static final String LOGO_ALT = "North Star Decorations logo: a Christmas tree with a star";

    public static final String CHART_CAPTION = "Figure 1. Revenue by region and month of the Christmas campaign.";
    public static final String CHART_ALT = "Bar chart of the revenue of each region in October, November and December.";
    public static final String REGIONS_INTRO = "Each region adds the invoices of the shops it supplies. "
            + "The share is the region's revenue divided by the revenue of the campaign.";
    public static final String DETAIL_INTRO = "Every invoice of the campaign, grouped by region and ordered by date. "
            + "Each group ends with its subtotal and the table ends with the grand total.";
    public static final String MATRIX_INTRO = "Revenue of each product in the twelve months of 2026, in whole euros. "
            + "The last three columns are the Christmas campaign of this report.";

    public static final String INSIGHT_TITLE = "Key insight";

    public static final List<String> NOTES = List.of(
            "Revenue is the invoiced amount before VAT. Each invoice belongs to the region of its customer, and "
                    + "customers keep the spelling of their registered names, so the report needs a font that "
                    + "covers the Latin, Greek and Cyrillic scripts.",
            "Typography check: “double quotes”, ‘single quotes’, an en dash in 24–26 December, "
                    + "an em dash — an ellipsis… ± 2 %, 3 × 4, 7 ‰, ½ and ¾, "
                    + "2.5 mm² and 4 °C.");

    public static final List<String> NOTE_BULLETS = List.of(
            "Source: the invoicing ledger of the ERP, closed on the first working day of January.",
            "Amounts in euros rounded to cents; the product matrix rounds them to whole euros.",
            "Comparisons with the previous Christmas campaign use the same customer base.");

    public static final String DASHBOARD_TEXT = "Open the live Christmas sales dashboard";
    public static final String DASHBOARD_URL = "https://example.com/sales/christmas-2026";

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
