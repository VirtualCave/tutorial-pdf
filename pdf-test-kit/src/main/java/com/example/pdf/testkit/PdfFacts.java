package com.example.pdf.testkit;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentCatalog;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.common.PDMetadata;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.pdmodel.interactive.action.PDAction;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionGoTo;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotation;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode;
import org.apache.pdfbox.text.PDFTextStripper;

/**
 * What a generated PDF contains, read back with PDFBox: the same facts for every engine, whatever the library
 * that wrote the file.
 *
 * @param pageTexts     the text of each page, normalised with {@link #normalize(String)}
 * @param pageSizes     width and height of each page in points, after applying the page rotation
 * @param fonts         the names of the fonts used anywhere, for example {@code ABCDEF+NotoSans-Bold}
 * @param linkPages     for each internal link (an action or a destination), the index of the page it sits on
 * @param tagged        whether the document has a structure tree, the basis of accessibility
 */
public record PdfFacts(int size, List<String> pageTexts, List<double[]> pageSizes, Set<String> fonts,
                       Set<String> notEmbeddedFonts, int images, List<String> uris, List<Integer> linkPages,
                       List<String> outline, String title, String author, String language, String xmp,
                       boolean tagged) {

    public static PdfFacts read(byte[] pdf) {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            List<String> texts = new ArrayList<>();
            List<double[]> sizes = new ArrayList<>();
            Set<String> fonts = new TreeSet<>();
            Set<String> notEmbedded = new TreeSet<>();
            Set<Object> images = Collections.newSetFromMap(new IdentityHashMap<>());
            List<String> uris = new ArrayList<>();
            List<Integer> linkPages = new ArrayList<>();

            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            for (int i = 0; i < document.getNumberOfPages(); i++) {
                PDPage page = document.getPage(i);
                stripper.setStartPage(i + 1);
                stripper.setEndPage(i + 1);
                texts.add(normalize(stripper.getText(document)));

                PDRectangle box = page.getMediaBox();
                boolean rotated = page.getRotation() % 180 != 0;
                sizes.add(rotated ? new double[] {box.getHeight(), box.getWidth()}
                        : new double[] {box.getWidth(), box.getHeight()});

                collectResources(page.getResources(), fonts, notEmbedded, images, Collections.newSetFromMap(new IdentityHashMap<>()));
                for (PDAnnotation annotation : page.getAnnotations()) {
                    if (annotation instanceof PDAnnotationLink link) {
                        PDAction action = link.getAction();
                        if (action instanceof PDActionURI uri) {
                            uris.add(uri.getURI());
                        } else if (action instanceof PDActionGoTo || link.getDestination() != null) {
                            linkPages.add(i);
                        }
                    }
                }
            }

            PDDocumentCatalog catalog = document.getDocumentCatalog();
            List<String> outline = new ArrayList<>();
            if (catalog.getDocumentOutline() != null) {
                collectOutline(catalog.getDocumentOutline(), outline);
            }
            PDMetadata metadata = catalog.getMetadata();
            String xmp = "";
            if (metadata != null) {
                try (InputStream in = metadata.exportXMPMetadata()) {
                    xmp = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
            return new PdfFacts(pdf.length, List.copyOf(texts), List.copyOf(sizes), fonts, notEmbedded, images.size(),
                    List.copyOf(uris), List.copyOf(linkPages), List.copyOf(outline),
                    document.getDocumentInformation().getTitle(), document.getDocumentInformation().getAuthor(),
                    catalog.getLanguage(), xmp, catalog.getStructureTreeRoot() != null);
        } catch (IOException e) {
            throw new IllegalStateException("not a readable PDF", e);
        }
    }

    public int pageCount() {
        return pageTexts.size();
    }

    public String allText() {
        return String.join(" ", pageTexts);
    }

    public boolean landscape(int page) {
        return pageSizes.get(page)[0] > pageSizes.get(page)[1];
    }

    /**
     * Makes texts comparable across engines: compatibility characters become their plain form (a ligature
     * becomes two letters) and every run of white space, including a line break, becomes one space.
     */
    public static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKC).replaceAll("[\\s\\u00A0\\u202F]+", " ").strip();
    }

    /** Fonts and images can sit in the page resources or inside form XObjects nested at any depth. */
    private static void collectResources(PDResources resources, Set<String> fonts, Set<String> notEmbedded,
                                         Set<Object> images, Set<Object> visited) throws IOException {
        if (resources == null || !visited.add(resources.getCOSObject())) {
            return;
        }
        for (COSName name : resources.getFontNames()) {
            PDFont font = resources.getFont(name);
            if (font != null) {
                fonts.add(font.getName());
                if (!font.isEmbedded()) {
                    notEmbedded.add(font.getName());
                }
            }
        }
        for (COSName name : resources.getXObjectNames()) {
            PDXObject xobject = resources.getXObject(name);
            if (xobject instanceof PDImageXObject) {
                images.add(xobject.getCOSObject());
            } else if (xobject instanceof PDFormXObject form) {
                collectResources(form.getResources(), fonts, notEmbedded, images, visited);
            }
        }
    }

    private static void collectOutline(PDOutlineNode node, List<String> titles) {
        for (PDOutlineItem item : node.children()) {
            titles.add(normalize(item.getTitle()));
            collectOutline(item, titles);
        }
    }
}
