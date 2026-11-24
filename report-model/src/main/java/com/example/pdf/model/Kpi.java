package com.example.pdf.model;

/**
 * A card of the executive summary.
 *
 * @param value    the formatted figure, for example {@code €412,345.10}
 * @param change   the formatted change against the previous Christmas campaign, for example {@code +8.4 %}
 * @param positive whether the change is good news, which the cards show in a different colour
 */
public record Kpi(String label, String value, String change, boolean positive) {
}
