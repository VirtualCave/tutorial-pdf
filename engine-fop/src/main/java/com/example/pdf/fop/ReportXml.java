package com.example.pdf.fop;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;

import com.example.pdf.model.Formats;
import com.example.pdf.model.Kpi;
import com.example.pdf.model.ProductMonthRow;
import com.example.pdf.model.RegionSales;
import com.example.pdf.model.ReportAssets;
import com.example.pdf.model.ReportText;
import com.example.pdf.model.SaleLine;
import com.example.pdf.model.SalesReport;
import com.example.pdf.model.Section;

/**
 * The report as a plain XML document, the input of the XSLT stylesheet. Every value is already formatted, so
 * the stylesheet only decides where things go and how they look, never what they say.
 */
final class ReportXml {

    private static final XMLOutputFactory FACTORY = XMLOutputFactory.newFactory();

    private ReportXml() {
    }

    static byte[] write(SalesReport report) throws XMLStreamException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(64 * 1024 + report.lineCount() * 256);
        XMLStreamWriter xml = FACTORY.createXMLStreamWriter(out, StandardCharsets.UTF_8.name());
        xml.writeStartDocument(StandardCharsets.UTF_8.name(), "1.0");
        xml.writeStartElement("report");
        xml.writeAttribute("lang", ReportText.LANGUAGE);
        xml.writeAttribute("quarter", report.quarter());

        metadata(xml, report);
        texts(xml);
        empty(xml, "images", "logo", dataUri(ReportAssets.logoPng()), "chart", dataUri(report.chartPng()),
                "band", dataUri(ReportAssets.Decoration.BAND.png()),
                "garland", dataUri(ReportAssets.Decoration.GARLAND.png()),
                "scene", dataUri(ReportAssets.Decoration.SCENE.png()),
                "holly", dataUri(ReportAssets.Decoration.HOLLY.png()),
                "tree", dataUri(ReportAssets.Decoration.TREE.png()));
        xml.writeStartElement("sections");
        for (Section section : Section.values()) {
            element(xml, "section", section.heading(), "id", section.id());
        }
        xml.writeEndElement();

        xml.writeStartElement("summary");
        for (String paragraph : report.summary()) {
            element(xml, "p", paragraph);
        }
        for (Kpi kpi : report.kpis()) {
            empty(xml, "kpi", "label", kpi.label(), "value", kpi.value(), "change", kpi.change(),
                    "positive", String.valueOf(kpi.positive()));
        }
        element(xml, "insight", report.insight());
        xml.writeEndElement();

        regions(xml, report);
        detail(xml, report);
        matrix(xml, report);

        xml.writeStartElement("notes");
        element(xml, "p", ReportText.NOTES.get(0));
        for (String bullet : ReportText.NOTE_BULLETS) {
            element(xml, "bullet", bullet);
        }
        element(xml, "p", ReportText.NOTES.get(1));
        xml.writeEndElement();

        xml.writeEndElement();
        xml.writeEndDocument();
        xml.close();
        return out.toByteArray();
    }

    private static void metadata(XMLStreamWriter xml, SalesReport report) throws XMLStreamException {
        empty(xml, "metadata", "title", ReportText.documentTitle(report), "author", ReportText.AUTHOR,
                "subject", ReportText.TITLE + " - " + ReportText.SUBTITLE, "keywords", ReportText.KEYWORDS);
    }

    private static void texts(XMLStreamWriter xml) throws XMLStreamException {
        // The footer is "Page X of Y" with both numbers filled in by FOP: keep the words around them
        String pageOf = ReportText.pageOf(1, 2);
        String pagePrefix = pageOf.substring(0, pageOf.indexOf('1'));
        String pageSeparator = pageOf.substring(pageOf.indexOf('1') + 1, pageOf.lastIndexOf('2'));
        empty(xml, "texts",
                "company", ReportText.COMPANY,
                "title", ReportText.TITLE,
                "subtitle", ReportText.SUBTITLE,
                "greeting", ReportText.GREETING,
                "preparedBy", ReportText.PREPARED_BY,
                "confidential", ReportText.CONFIDENTIAL,
                "contents", ReportText.CONTENTS,
                "header", ReportText.header(),
                "logoAlt", ReportText.LOGO_ALT,
                "chartAlt", ReportText.CHART_ALT,
                "chartCaption", ReportText.CHART_CAPTION,
                "regionsIntro", ReportText.REGIONS_INTRO,
                "detailIntro", ReportText.DETAIL_INTRO,
                "matrixIntro", ReportText.MATRIX_INTRO,
                "insightTitle", ReportText.INSIGHT_TITLE,
                "grandTotal", ReportText.GRAND_TOTAL,
                "productColumn", ReportText.MATRIX_PRODUCT_COLUMN,
                "totalColumn", ReportText.TOTAL_COLUMN,
                "dashboardText", ReportText.DASHBOARD_TEXT,
                "dashboardUrl", ReportText.DASHBOARD_URL,
                "pagePrefix", pagePrefix,
                "pageSeparator", pageSeparator);
    }

    private static void regions(XMLStreamWriter xml, SalesReport report) throws XMLStreamException {
        xml.writeStartElement("regions");
        columns(xml, ReportText.REGION_COLUMNS);
        for (RegionSales region : report.regions()) {
            empty(xml, "row", "region", region.region(), "invoices", Formats.number(region.lines().size()),
                    "units", Formats.number(region.units()), "revenue", Formats.money(region.subtotal()),
                    "share", Formats.share(region.subtotal(), report.grandTotal()));
        }
        empty(xml, "total", "invoices", Formats.number(report.lineCount()), "units", Formats.number(report.units()),
                "revenue", Formats.money(report.grandTotal()),
                "share", Formats.share(report.grandTotal(), report.grandTotal()));
        xml.writeEndElement();
    }

    private static void detail(XMLStreamWriter xml, SalesReport report) throws XMLStreamException {
        xml.writeStartElement("detail");
        columns(xml, ReportText.DETAIL_COLUMNS);
        for (RegionSales region : report.regions()) {
            xml.writeStartElement("region");
            xml.writeAttribute("header", ReportText.regionHeader(region));
            xml.writeAttribute("subtotal", ReportText.subtotal(region.region()));
            xml.writeAttribute("units", Formats.number(region.units()));
            xml.writeAttribute("amount", Formats.money(region.subtotal()));
            for (SaleLine line : region.lines()) {
                empty(xml, "line", "invoice", line.invoice(), "date", Formats.date(line.date()),
                        "customer", line.customer(), "product", line.product(), "units", String.valueOf(line.units()),
                        "price", Formats.money(line.unitPrice()), "amount", Formats.money(line.amount()));
            }
            xml.writeEndElement();
        }
        empty(xml, "total", "units", Formats.number(report.units()), "amount", Formats.money(report.grandTotal()));
        xml.writeEndElement();
    }

    private static void matrix(XMLStreamWriter xml, SalesReport report) throws XMLStreamException {
        int quarterStart = report.months().size() - 3;
        xml.writeStartElement("matrix");
        for (int m = 0; m < report.months().size(); m++) {
            element(xml, "month", report.months().get(m), "quarter", String.valueOf(m >= quarterStart));
        }
        for (ProductMonthRow row : report.matrix()) {
            xml.writeStartElement("row");
            xml.writeAttribute("product", row.product());
            xml.writeAttribute("total", Formats.wholeMoney(row.total()));
            amounts(xml, row.amounts(), quarterStart);
            xml.writeEndElement();
        }
        xml.writeStartElement("totals");
        xml.writeAttribute("total", Formats.wholeMoney(report.matrixTotal()));
        amounts(xml, report.monthTotals(), quarterStart);
        xml.writeEndElement();
        xml.writeEndElement();
    }

    private static void amounts(XMLStreamWriter xml, List<BigDecimal> amounts, int quarterStart) throws XMLStreamException {
        for (int m = 0; m < amounts.size(); m++) {
            element(xml, "amount", Formats.wholeMoney(amounts.get(m)), "quarter", String.valueOf(m >= quarterStart));
        }
    }

    private static void columns(XMLStreamWriter xml, List<String> names) throws XMLStreamException {
        xml.writeStartElement("columns");
        for (String name : names) {
            element(xml, "column", name);
        }
        xml.writeEndElement();
    }

    /** An element with text content and optional attributes given as name, value pairs. */
    private static void element(XMLStreamWriter xml, String name, String text, String... attributes)
            throws XMLStreamException {
        xml.writeStartElement(name);
        for (int i = 0; i < attributes.length; i += 2) {
            xml.writeAttribute(attributes[i], attributes[i + 1]);
        }
        xml.writeCharacters(text);
        xml.writeEndElement();
    }

    private static void empty(XMLStreamWriter xml, String name, String... attributes) throws XMLStreamException {
        xml.writeEmptyElement(name);
        for (int i = 0; i < attributes.length; i += 2) {
            xml.writeAttribute(attributes[i], attributes[i + 1]);
        }
    }

    private static String dataUri(byte[] png) {
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(png);
    }
}
