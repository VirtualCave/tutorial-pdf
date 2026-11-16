package com.example.pdf.testkit;

import java.io.ByteArrayInputStream;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.verapdf.gf.foundry.VeraGreenfieldFoundryProvider;
import org.verapdf.pdfa.Foundries;
import org.verapdf.pdfa.PDFAParser;
import org.verapdf.pdfa.PDFAValidator;
import org.verapdf.pdfa.flavours.PDFAFlavour;
import org.verapdf.pdfa.results.ValidationResult;
import org.verapdf.pdfa.validation.profiles.Rule;
import org.verapdf.pdfa.validation.profiles.RuleId;

/**
 * Checks the PDF against the ISO standards with veraPDF, the validator of the PDF Association.
 *
 * <ul>
 *   <li>PDF/A (ISO 19005), long-term archiving: validated against the part and level the file declares in its
 *       XMP metadata. A file that declares nothing is not PDF/A.</li>
 *   <li>PDF/UA-1 (ISO 14289-1), accessibility: always validated, because a document can be accessible in
 *       practice only when it is tagged.</li>
 * </ul>
 */
public final class Conformance {

    private static final Pattern PDFA_PART = Pattern.compile("pdfaid:part(?:>|=\")(\\d)");
    private static final Pattern PDFA_LEVEL = Pattern.compile("pdfaid:conformance(?:>|=\")([ABUabu])");
    private static final Pattern PDFUA_PART = Pattern.compile("pdfuaid:part(?:>|=\")(\\d)");

    /**
     * @param pdfA         the declared PDF/A flavour, for example {@code PDF/A-2U}, or null
     * @param pdfAFailures the PDF/A rules that failed, most frequent first
     * @param pdfUa        whether the file declares PDF/UA-1
     * @param pdfUaValid   whether the file passes every PDF/UA-1 rule
     */
    public record Report(String pdfA, boolean pdfAValid, List<String> pdfAFailures, boolean pdfUa,
                         boolean pdfUaValid, List<String> pdfUaFailures) {
    }

    static {
        VeraGreenfieldFoundryProvider.initialise();
    }

    private Conformance() {
    }

    public static Report check(byte[] pdf, String xmp) throws Exception {
        String pdfA = null;
        boolean pdfAValid = false;
        List<String> pdfAFailures = List.of();
        Matcher part = PDFA_PART.matcher(xmp);
        Matcher level = PDFA_LEVEL.matcher(xmp);
        if (part.find()) {
            String id = part.group(1) + (level.find() ? level.group(1).toLowerCase(Locale.ROOT) : "");
            pdfA = "PDF/A-" + id.toUpperCase(Locale.ROOT);
            Outcome outcome = validate(pdf, PDFAFlavour.fromString(id));
            pdfAValid = outcome.valid();
            pdfAFailures = outcome.failures();
        }
        Outcome ua = validate(pdf, PDFAFlavour.PDFUA_1);
        return new Report(pdfA, pdfAValid, pdfAFailures, PDFUA_PART.matcher(xmp).find(), ua.valid(), ua.failures());
    }

    private record Outcome(boolean valid, List<String> failures) {
    }

    private static Outcome validate(byte[] pdf, PDFAFlavour flavour) throws Exception {
        try (PDFAParser parser = Foundries.defaultInstance().createParser(new ByteArrayInputStream(pdf), flavour);
             PDFAValidator validator = Foundries.defaultInstance().createValidator(flavour, false)) {
            ValidationResult result = validator.validate(parser);
            return new Outcome(result.isCompliant(), failures(result, validator));
        }
    }

    /** {@code 7.1-3 (12x): Content shall be marked as Artifact or tagged as real content} */
    private static List<String> failures(ValidationResult result, PDFAValidator validator) {
        return result.getFailedChecks().entrySet().stream()
                .sorted(Map.Entry.<RuleId, Integer>comparingByValue(Comparator.reverseOrder()))
                .map(e -> {
                    Rule rule = validator.getProfile().getRuleByRuleId(e.getKey());
                    String description = rule == null ? "" : ": " + rule.getDescription();
                    return e.getKey().getClause() + "-" + e.getKey().getTestNumber() + " (" + e.getValue() + "x)" + description;
                })
                .toList();
    }
}
