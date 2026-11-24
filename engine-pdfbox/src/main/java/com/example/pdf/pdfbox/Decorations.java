package com.example.pdf.pdfbox;

import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import com.example.pdf.model.ReportAssets.Decoration;

/**
 * The Christmas drawings of one document, each added to the file once: the holly sprig of every heading is the
 * same image object drawn on several pages, not a copy per page.
 */
final class Decorations {

    private final PDDocument document;
    private final Map<Decoration, PDImageXObject> images = new EnumMap<>(Decoration.class);

    Decorations(PDDocument document) {
        this.document = document;
    }

    PDImageXObject get(Decoration decoration) throws IOException {
        PDImageXObject image = images.get(decoration);
        if (image == null) {
            // createFromByteArray keeps the compressed data of the PNG instead of encoding the pixels again
            image = PDImageXObject.createFromByteArray(document, decoration.png(), decoration.file());
            images.put(decoration, image);
        }
        return image;
    }
}
