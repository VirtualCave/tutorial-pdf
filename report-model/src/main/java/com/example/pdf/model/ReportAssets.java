package com.example.pdf.model;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/** Binary resources shared by every engine: the Noto Sans font files, the company logo and the Christmas decorations. */
public final class ReportAssets {

    /** The family name that templates and engines use to refer to the embedded font. */
    public static final String FONT_FAMILY = "Noto Sans";

    public enum FontStyle {
        REGULAR("NotoSans-Regular.ttf"),
        BOLD("NotoSans-Bold.ttf"),
        ITALIC("NotoSans-Italic.ttf");

        private final String file;

        FontStyle(String file) {
            this.file = file;
        }

        public String file() {
            return file;
        }
    }

    /**
     * The Christmas illustrations. All of them are opaque PNGs without an alpha channel, so that they are valid in
     * every PDF/A level and in the PDF/A checker of OpenPDF, and all of them are decoration: engines that tag the
     * document mark them as artifacts, which screen readers skip. Each one is printed at its size in millimetres.
     */
    public enum Decoration {
        /** The background of the cover band, 210 x 135 mm from the top of the page: snow and stars on pine. */
        BAND("band.png", 210, 135),
        /** Hangs from the cover band across the full width of the page: baubles, holly and snowflakes. */
        GARLAND("garland.png", 210, 28),
        /** The foot of the cover, its bottom edge on the bottom of the page: hills, fir trees, a snowman, presents. */
        SCENE("scene.png", 210, 50),
        /** At the right end of every section heading, standing on its rule. */
        HOLLY("holly.png", 14, 7),
        /** Centred at the end of the notes, 12 mm below the last paragraph: a decorated tree with presents. */
        TREE("tree.png", 60, 52);

        private final String file;
        private final int widthMm;
        private final int heightMm;

        Decoration(String file, int widthMm, int heightMm) {
            this.file = file;
            this.widthMm = widthMm;
            this.heightMm = heightMm;
        }

        public String file() {
            return file;
        }

        public int widthMm() {
            return widthMm;
        }

        public int heightMm() {
            return heightMm;
        }

        /** The PNG file, read once. */
        public byte[] png() {
            return decoration(this);
        }
    }

    /** The distance from the last paragraph of the notes to the tree. */
    public static final int TREE_GAP_MM = 12;

    private static final Map<FontStyle, byte[]> FONTS = new EnumMap<>(FontStyle.class);
    private static final Map<Decoration, byte[]> DECORATIONS = new EnumMap<>(Decoration.class);
    private static byte[] logo;

    private ReportAssets() {
    }

    public static synchronized byte[] font(FontStyle style) {
        return FONTS.computeIfAbsent(style, s -> read("fonts/" + s.file()));
    }

    /** The font as a classpath URL, for engines that load fonts by location instead of by content. */
    public static URL fontUrl(FontStyle style) {
        return resource("fonts/" + style.file());
    }

    /** A 400 x 400 PNG with a transparent background. */
    public static synchronized byte[] logoPng() {
        if (logo == null) {
            logo = read("images/logo.png");
        }
        return logo;
    }

    private static synchronized byte[] decoration(Decoration decoration) {
        return DECORATIONS.computeIfAbsent(decoration, d -> read("images/" + d.file()));
    }

    private static URL resource(String name) {
        return Objects.requireNonNull(ReportAssets.class.getResource(name), "missing resource " + name);
    }

    private static byte[] read(String name) {
        try (InputStream in = resource(name).openStream()) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
