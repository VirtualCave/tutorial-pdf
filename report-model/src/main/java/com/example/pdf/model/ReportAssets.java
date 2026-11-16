package com.example.pdf.model;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/** Binary resources shared by every engine: the Noto Sans font files and the company logo. */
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

    private static final Map<FontStyle, byte[]> FONTS = new EnumMap<>(FontStyle.class);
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
