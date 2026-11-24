package com.example.pdf.html;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import com.example.pdf.model.Formats;
import com.example.pdf.model.RegionSales;
import com.example.pdf.model.ReportAssets;
import com.example.pdf.model.ReportText;
import com.example.pdf.model.SalesReport;
import com.example.pdf.model.Section;

/**
 * Renders the report as well-formed XHTML: the template {@code report.html} plus the print stylesheet
 * {@code report.css}. Images travel inside the document as {@code data:} URIs, so the result needs no base URI.
 */
public final class HtmlReport {

    /** How the document gets its fonts. */
    public enum Fonts {
        /** The engine registers Noto Sans through its own API; the HTML only names the family. */
        REGISTERED_BY_ENGINE,
        /** The HTML carries the font files as {@code @font-face} rules with {@code data:} URIs (browsers). */
        EMBEDDED_IN_HTML
    }

    private static final TemplateEngine ENGINE = createEngine();

    private HtmlReport() {
    }

    public static String render(SalesReport report, Fonts fonts) {
        Context css = new Context(Locale.ENGLISH);
        css.setVariable("header", ReportText.header());
        css.setVariable("quarter", report.quarter());
        css.setVariable("confidential", ReportText.CONFIDENTIAL);
        for (ReportAssets.Decoration decoration : ReportAssets.Decoration.values()) {
            css.setVariable(decoration.name().toLowerCase(Locale.ROOT) + "Png", dataUri("image/png", decoration.png()));
        }

        Context context = new Context(Locale.ENGLISH);
        context.setVariable("report", report);
        context.setVariable("view", new View());
        context.setVariable("t", Texts.INSTANCE);
        context.setVariable("sections", List.of(Section.values()));
        context.setVariable("css", ENGINE.process("report.css", css));
        context.setVariable("fontFaces", fonts == Fonts.EMBEDDED_IN_HTML ? fontFaces() : "");
        context.setVariable("logo", dataUri("image/png", ReportAssets.logoPng()));
        context.setVariable("chart", dataUri("image/png", report.chartPng()));
        return ENGINE.process("report.html", context);
    }

    /**
     * Helpers the template calls. Thymeleaf evaluates expressions with OGNL, which calls instance methods but not
     * static ones, so this class exposes the shared formats and texts as instance methods.
     */
    public static final class View {

        public String money(BigDecimal amount) {
            return Formats.money(amount);
        }

        public String wholeMoney(BigDecimal amount) {
            return Formats.wholeMoney(amount);
        }

        public String number(long value) {
            return Formats.number(value);
        }

        public String date(LocalDate date) {
            return Formats.date(date);
        }

        public String share(BigDecimal part, BigDecimal total) {
            return Formats.share(part, total);
        }

        public String regionHeader(RegionSales region) {
            return ReportText.regionHeader(region);
        }

        public String subtotal(RegionSales region) {
            return ReportText.subtotal(region.region());
        }

        public String documentTitle(SalesReport report) {
            return ReportText.documentTitle(report);
        }
    }

    /** The constants of {@link ReportText}, reachable from the template as {@code t.title()}. */
    public record Texts(String company, String title, String subtitle, String author, String preparedBy,
                                   String confidential, String greeting, String contents, String language,
                                   String keywords,
                                   String header, String logoAlt, String chartCaption, String chartAlt,
                                   String regionsIntro, String detailIntro, String matrixIntro, String insightTitle,
                                   List<String> notes, List<String> noteBullets, String dashboardText,
                                   String dashboardUrl, List<String> detailColumns, List<String> regionColumns,
                                   String matrixProductColumn, String totalColumn, String grandTotal) {

        static final Texts INSTANCE = new Texts(ReportText.COMPANY, ReportText.TITLE,
                ReportText.SUBTITLE, ReportText.AUTHOR, ReportText.PREPARED_BY, ReportText.CONFIDENTIAL,
                ReportText.GREETING, ReportText.CONTENTS, ReportText.LANGUAGE, ReportText.KEYWORDS, ReportText.header(),
                ReportText.LOGO_ALT, ReportText.CHART_CAPTION, ReportText.CHART_ALT, ReportText.REGIONS_INTRO,
                ReportText.DETAIL_INTRO, ReportText.MATRIX_INTRO, ReportText.INSIGHT_TITLE, ReportText.NOTES,
                ReportText.NOTE_BULLETS, ReportText.DASHBOARD_TEXT, ReportText.DASHBOARD_URL,
                ReportText.DETAIL_COLUMNS, ReportText.REGION_COLUMNS, ReportText.MATRIX_PRODUCT_COLUMN,
                ReportText.TOTAL_COLUMN, ReportText.GRAND_TOTAL);
    }

    private static String fontFaces() {
        StringBuilder css = new StringBuilder();
        for (ReportAssets.FontStyle style : ReportAssets.FontStyle.values()) {
            css.append("@font-face { font-family: '").append(ReportAssets.FONT_FAMILY).append("'; ")
                    .append("font-weight: ").append(style == ReportAssets.FontStyle.BOLD ? 700 : 400).append("; ")
                    .append("font-style: ").append(style == ReportAssets.FontStyle.ITALIC ? "italic" : "normal").append("; ")
                    .append("src: url(").append(dataUri("font/ttf", ReportAssets.font(style))).append("); }\n");
        }
        return css.toString();
    }

    private static String dataUri(String mediaType, byte[] content) {
        return "data:" + mediaType + ";base64," + Base64.getEncoder().encodeToString(content);
    }

    /** One engine for both files: {@code report.html} in HTML mode, {@code report.css} in CSS mode. */
    private static TemplateEngine createEngine() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver(HtmlReport.class.getClassLoader());
        resolver.setPrefix("com/example/pdf/html/");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCSSTemplateModePatterns(Set.of("*.css"));
        resolver.setCharacterEncoding(StandardCharsets.UTF_8.name());
        TemplateEngine engine = new TemplateEngine();
        engine.setTemplateResolver(resolver);
        return engine;
    }
}
