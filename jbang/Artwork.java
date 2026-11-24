///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 25+
//DEPS info.picocli:picocli:4.7.7

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.QuadCurve2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import java.util.concurrent.Callable;

import javax.imageio.ImageIO;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

/**
 * Draws the Christmas artwork of the report with Java 2D: the logo, a transparent PNG, and the five decorations of
 * ReportAssets.Decoration, opaque PNGs without an alpha channel so that they are valid in every PDF/A level. Each
 * decoration is drawn in millimetres at the size the engines print it, at 200 or 300 dpi.
 * <p>
 * Usage: {@code jbang artwork [--out report-model/src/main/resources/com/example/pdf/model/images]}
 */
@Command(name = "artwork", mixinStandardHelpOptions = true,
        description = "Draws the logo and the Christmas decorations of the report as PNG files.")
public class Artwork implements Callable<Integer> {

    private static final Color RED = new Color(0xC62828);
    private static final Color DARK_RED = new Color(0x8E1C1C);
    private static final Color GOLD = new Color(0xD4A017);
    private static final Color LIGHT_GOLD = new Color(0xF2C94C);
    private static final Color PINE = new Color(0x123B2A);
    private static final Color GREEN = new Color(0x2E7D4F);
    private static final Color DARK_GREEN = new Color(0x1F5B3A);
    private static final Color SNOW = new Color(0xC9D6CE);
    private static final Color SNOW_ON_PINE = new Color(0x3C6A54);
    private static final Color HILL_BACK = new Color(0xDCE8EE);
    private static final Color HILL_FRONT = new Color(0xEEF4F7);
    private static final Color OUTLINE = new Color(0xA9BCC6);
    private static final Color TRUNK = new Color(0x6D4C2F);

    @Option(names = "--out", defaultValue = "report-model/src/main/resources/com/example/pdf/model/images",
            description = "Folder of the PNG files (default: ${DEFAULT-VALUE}).")
    Path out;

    public static void main(String[] args) {
        System.exit(new CommandLine(new Artwork()).execute(args));
    }

    @Override
    public Integer call() throws Exception {
        Files.createDirectories(out);
        write(logo(), "logo.png");
        write(band(), "band.png");
        write(garland(), "garland.png");
        write(scene(), "scene.png");
        write(hollySprig(), "holly.png");
        write(giftTree(), "tree.png");
        return 0;
    }

    private void write(BufferedImage image, String name) throws Exception {
        ImageIO.write(image, "png", out.resolve(name).toFile());
        System.out.printf("Written %s (%d x %d px)%n", out.resolve(name), image.getWidth(), image.getHeight());
    }

    // ------------------------------------------------------------------ the six images

    /** 400 x 400, transparent: a red disc with a white ring and a white fir tree with a star and baubles. */
    static BufferedImage logo() {
        BufferedImage image = new BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = smooth(image);
        g.setColor(RED);
        g.fill(new Ellipse2D.Double(10, 10, 380, 380));
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(10));
        g.draw(new Ellipse2D.Double(34, 34, 332, 332));
        // A fir tree of three tiers on a trunk, with a star on top and a few baubles
        g.setColor(TRUNK);
        g.fill(new RoundRectangle2D.Double(184, 296, 32, 36, 6, 6));
        g.setColor(Color.WHITE);
        g.fill(tier(200, 110, 66, 88));
        g.fill(tier(200, 156, 90, 90));
        g.fill(tier(200, 204, 110, 92));
        g.setColor(LIGHT_GOLD);
        g.fill(star(200, 92, 40, 16, 5));
        double[][] dots = {{176, 186}, {226, 230}, {164, 266}, {212, 284}, {240, 278}, {196, 152}};
        for (int i = 0; i < dots.length; i++) {
            g.setColor(i % 2 == 0 ? RED : LIGHT_GOLD);
            g.fill(new Ellipse2D.Double(dots[i][0] - 9, dots[i][1] - 9, 18, 18));
        }
        g.dispose();
        return image;
    }

    /** The cover band, 210 x 135 mm: snow and gold sparkles on pine, leaving room for the logo and company name. */
    static BufferedImage band() {
        int dpi = 200;
        double mm = dpi / 25.4;
        BufferedImage image = canvas(210, 135, dpi, PINE);
        Graphics2D g = smooth(image);
        // A fixed seed: the same snowfall every time the artwork is drawn
        Random random = new Random(2026);
        for (int i = 0; i < 70; i++) {
            double x = random.nextDouble() * 210;
            double y = 4 + random.nextDouble() * 124;
            if (keepClear(x, y)) {
                continue;
            }
            double r = 1.2 + random.nextDouble() * 3.4;
            snowflake(g, x * mm, y * mm, r * mm, SNOW_ON_PINE);
        }
        g.setColor(new Color(0xE6EEE9));
        for (int i = 0; i < 160; i++) {
            double x = random.nextDouble() * 210;
            double y = random.nextDouble() * 135;
            if (keepClear(x, y)) {
                continue;
            }
            double r = (0.25 + random.nextDouble() * 0.45) * mm;
            g.fill(new Ellipse2D.Double(x * mm - r, y * mm - r, 2 * r, 2 * r));
        }
        double[][] sparkles = {{150, 22, 3.2}, {182, 48, 2.2}, {135, 70, 1.8}, {195, 95, 2.8}, {160, 112, 2},
                {30, 102, 2.4}, {88, 118, 1.8}, {112, 92, 1.6}, {10, 12, 1.8}, {204, 14, 1.6}};
        for (double[] s : sparkles) {
            g.setColor(LIGHT_GOLD);
            g.fill(star(s[0] * mm, s[1] * mm, s[2] * mm, s[2] * mm * 0.28, 4));
        }
        // A crescent moon in the top right corner
        g.setColor(new Color(0xF6E7B0));
        Area moon = new Area(new Ellipse2D.Double(172 * mm, 14 * mm, 20 * mm, 20 * mm));
        moon.subtract(new Area(new Ellipse2D.Double(177.5 * mm, 11 * mm, 20 * mm, 20 * mm)));
        g.fill(moon);
        g.dispose();
        return image;
    }

    /** The areas of the band without snow, in millimetres: the logo and company name, and the moon. */
    private static boolean keepClear(double x, double y) {
        return x < 100 && y > 24 && y < 74 || x > 166 && x < 196 && y > 8 && y < 40;
    }

    /** The full width of the A4 cover (210 mm) by 28 mm at 300 dpi, on white: baubles hanging from a gold rope. */
    static BufferedImage garland() {
        double mm = 300 / 25.4;
        BufferedImage image = canvas(210, 28, 300, Color.WHITE);
        Graphics2D g = smooth(image);
        // Snowflakes behind everything
        double[][] flakes = {{12, 20}, {31, 9}, {52, 22}, {74, 12}, {96, 24}, {118, 8}, {139, 21}, {161, 11},
                {183, 23}, {203, 14}, {44, 6}, {108, 17}, {152, 5}, {195, 4}, {6, 7}, {86, 5}};
        for (double[] f : flakes) {
            snowflake(g, f[0] * mm, f[1] * mm, 2.2 * mm, SNOW);
        }
        int scallops = 6;
        double span = 210.0 / scallops;
        double sag = 7;
        Color[] baubles = {RED, GOLD, GREEN};
        double[] strings = {4, 8, 5, 9, 4, 7};
        BasicStroke rope = new BasicStroke((float) (1.1 * mm), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        for (int i = 0; i < scallops; i++) {
            double x0 = i * span * mm;
            double x1 = (i + 1) * span * mm;
            double mid = (x0 + x1) / 2;
            g.setStroke(rope);
            g.setColor(GOLD);
            g.draw(new QuadCurve2D.Double(x0, 0, mid, 2 * sag * mm, x1, 0));
            double bottom = sag * mm;
            double length = strings[i] * mm;
            g.setStroke(new BasicStroke((float) (0.35 * mm)));
            g.draw(new Line2D.Double(mid, bottom, mid, bottom + length));
            bauble(g, mid, bottom + length, 4.6 * mm, baubles[i % baubles.length]);
        }
        // Holly where two scallops meet
        for (int i = 0; i <= scallops; i++) {
            holly(g, i * span * mm, 1.6 * mm, mm);
        }
        g.dispose();
        return image;
    }

    /** The foot of the cover, 210 x 50 mm on white: snowy hills, fir trees, a snowman and presents. */
    static BufferedImage scene() {
        int dpi = 300;
        double mm = dpi / 25.4;
        BufferedImage image = canvas(210, 50, dpi, Color.WHITE);
        Graphics2D g = smooth(image);
        double[][] flakes = {{14, 8}, {40, 4}, {66, 12}, {95, 6}, {122, 10}, {150, 5}, {176, 11}, {200, 7},
                {28, 18}, {110, 20}, {188, 22}, {58, 24}, {140, 17}};
        for (double[] f : flakes) {
            snowflake(g, f[0] * mm, f[1] * mm, 1.8 * mm, SNOW);
        }
        // Two rows of hills, with fir trees on the back ones
        g.setColor(HILL_BACK);
        g.fill(new Ellipse2D.Double(-30 * mm, 30 * mm, 150 * mm, 60 * mm));
        g.fill(new Ellipse2D.Double(90 * mm, 26 * mm, 160 * mm, 70 * mm));
        fir(g, 22 * mm, 36 * mm, 13 * mm, DARK_GREEN);
        fir(g, 34 * mm, 34.5 * mm, 16 * mm, GREEN);
        fir(g, 150 * mm, 31 * mm, 18 * mm, GREEN);
        fir(g, 165 * mm, 30 * mm, 21 * mm, DARK_GREEN);
        fir(g, 182 * mm, 32 * mm, 15 * mm, GREEN);
        g.setColor(HILL_FRONT);
        g.fill(new Ellipse2D.Double(-40 * mm, 40 * mm, 300 * mm, 50 * mm));
        g.setColor(OUTLINE);
        g.setStroke(new BasicStroke((float) (0.35 * mm)));
        g.draw(new Arc2D.Double(-40 * mm, 40 * mm, 300 * mm, 50 * mm, 15, 150, Arc2D.OPEN));
        snowman(g, 70 * mm, 46 * mm, mm);
        present(g, 92 * mm, 46.5 * mm, 11 * mm, 8 * mm, RED, LIGHT_GOLD, mm);
        present(g, 104 * mm, 46.5 * mm, 8 * mm, 11 * mm, GREEN, RED, mm);
        present(g, 113.5 * mm, 46.5 * mm, 9 * mm, 6 * mm, GOLD, DARK_GREEN, mm);
        present(g, 197 * mm, 46.5 * mm, 9 * mm, 7 * mm, RED, Color.WHITE, mm);
        // Two small firs on the front hill
        fir(g, 128 * mm, 45 * mm, 14 * mm, DARK_GREEN);
        fir(g, 8 * mm, 46 * mm, 12 * mm, GREEN);
        g.dispose();
        return image;
    }

    /** A holly sprig of 14 x 7 mm on white, for the end of each section heading. */
    static BufferedImage hollySprig() {
        int dpi = 300;
        double mm = dpi / 25.4;
        BufferedImage image = canvas(14, 7, dpi, Color.WHITE);
        Graphics2D g = smooth(image);
        double cx = 7 * mm;
        double cy = 3.6 * mm;
        g.setColor(GREEN);
        g.fill(hollyLeaf(cx, cy, -1, 6 * mm, 2.6 * mm, -0.25));
        g.setColor(DARK_GREEN);
        g.fill(hollyLeaf(cx, cy, 1, 6 * mm, 2.6 * mm, 0.25));
        double r = 1.05 * mm;
        g.setColor(DARK_RED);
        g.fill(new Ellipse2D.Double(cx - 1.9 * mm, cy - 1.6 * mm, 2 * r, 2 * r));
        g.setColor(RED);
        g.fill(new Ellipse2D.Double(cx - 0.1 * mm, cy - 1.9 * mm, 2 * r, 2 * r));
        g.fill(new Ellipse2D.Double(cx - 1.0 * mm, cy - 0.3 * mm, 2 * r, 2 * r));
        // A highlight on the top berry: blended on the white background, the image stays opaque
        g.setColor(new Color(255, 255, 255, 170));
        g.fill(new Ellipse2D.Double(cx + 0.35 * mm, cy - 1.55 * mm, 0.5 * mm, 0.5 * mm));
        g.dispose();
        return image;
    }

    /** The close of the notes page, 60 x 52 mm on white: a decorated tree with presents under it. */
    static BufferedImage giftTree() {
        int dpi = 300;
        double mm = dpi / 25.4;
        BufferedImage image = canvas(60, 52, dpi, Color.WHITE);
        Graphics2D g = smooth(image);
        double cx = 30 * mm;
        // Snow on the ground, the trunk and three tiers
        g.setColor(HILL_FRONT);
        g.fill(new Ellipse2D.Double(2 * mm, 44 * mm, 56 * mm, 8 * mm));
        g.setColor(TRUNK);
        g.fill(new Rectangle2D.Double(cx - 2.5 * mm, 40 * mm, 5 * mm, 6 * mm));
        double[][] tiers = {{9, 8.5, 12}, {16, 12.5, 13}, {24, 16.5, 16}};
        g.setColor(GREEN);
        for (double[] t : tiers) {
            g.fill(tier(cx, t[0] * mm, t[1] * mm, t[2] * mm));
        }
        // Gold tinsel across the tiers
        g.setColor(LIGHT_GOLD);
        g.setStroke(new BasicStroke((float) (0.6 * mm), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new QuadCurve2D.Double(cx - 6 * mm, 16 * mm, cx, 20 * mm, cx + 7.5 * mm, 17.5 * mm));
        g.draw(new QuadCurve2D.Double(cx - 10 * mm, 27 * mm, cx, 31 * mm, cx + 11 * mm, 27.5 * mm));
        g.draw(new QuadCurve2D.Double(cx - 14 * mm, 37 * mm, cx, 41 * mm, cx + 15 * mm, 37.5 * mm));
        double[][] balls = {{-3, 14}, {4, 19}, {-6, 23}, {7, 26}, {-1, 29}, {-11, 35}, {5, 34}, {12, 38}, {-5, 39}};
        Color[] colours = {RED, LIGHT_GOLD, Color.WHITE};
        double r = 1.3 * mm;
        for (int i = 0; i < balls.length; i++) {
            g.setColor(colours[i % colours.length]);
            g.fill(new Ellipse2D.Double(cx + balls[i][0] * mm - r, balls[i][1] * mm - r, 2 * r, 2 * r));
        }
        g.setColor(LIGHT_GOLD);
        g.fill(star(cx, 8 * mm, 4.4 * mm, 1.8 * mm, 5));
        present(g, cx - 19 * mm, 49 * mm, 10 * mm, 7 * mm, RED, LIGHT_GOLD, mm);
        present(g, cx + 9 * mm, 49 * mm, 8 * mm, 9 * mm, GOLD, RED, mm);
        present(g, cx + 18.5 * mm, 49 * mm, 7 * mm, 5 * mm, DARK_GREEN, Color.WHITE, mm);
        g.dispose();
        return image;
    }

    // ------------------------------------------------------------------ drawing helpers

    /** An opaque image of the given size in millimetres, filled with {@code background}. */
    private static BufferedImage canvas(double widthMm, double heightMm, int dpi, Color background) {
        BufferedImage image = new BufferedImage((int) Math.round(widthMm * dpi / 25.4),
                (int) Math.round(heightMm * dpi / 25.4), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(background);
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        g.dispose();
        return image;
    }

    private static Graphics2D smooth(BufferedImage image) {
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        return g;
    }

    /** A triangle with its apex at (cx, top), its half-width at the base and its height. */
    private static Path2D tier(double cx, double top, double halfWidth, double height) {
        Path2D.Double p = new Path2D.Double();
        p.moveTo(cx, top);
        p.lineTo(cx + halfWidth, top + height);
        p.lineTo(cx - halfWidth, top + height);
        p.closePath();
        return p;
    }

    /** A star of {@code points} points centred on (cx, cy). */
    private static GeneralPath star(double cx, double cy, double outer, double inner, int points) {
        GeneralPath p = new GeneralPath();
        for (int i = 0; i < points * 2; i++) {
            double r = i % 2 == 0 ? outer : inner;
            double a = -Math.PI / 2 + Math.PI * i / points;
            double x = cx + r * Math.cos(a);
            double y = cy + r * Math.sin(a);
            if (i == 0) {
                p.moveTo(x, y);
            } else {
                p.lineTo(x, y);
            }
        }
        p.closePath();
        return p;
    }

    /** A six-armed snowflake of radius {@code r} centred on (cx, cy). */
    private static void snowflake(Graphics2D g, double cx, double cy, double r, Color colour) {
        g.setColor(colour);
        g.setStroke(new BasicStroke((float) (r * 0.16), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int k = 0; k < 6; k++) {
            double a = Math.PI / 3 * k;
            g.draw(new Line2D.Double(cx, cy, cx + r * Math.cos(a), cy + r * Math.sin(a)));
            double bx = cx + r * 0.6 * Math.cos(a);
            double by = cy + r * 0.6 * Math.sin(a);
            for (int s = -1; s <= 1; s += 2) {
                double b = a + s * Math.PI / 4;
                g.draw(new Line2D.Double(bx, by, bx + r * 0.35 * Math.cos(b), by + r * 0.35 * Math.sin(b)));
            }
        }
    }

    /** A bauble hanging from its cap at (cx, top), with a band and a highlight. */
    private static void bauble(Graphics2D g, double cx, double top, double radius, Color color) {
        double capWidth = radius * 0.7;
        double capHeight = radius * 0.4;
        g.setColor(GOLD);
        g.fill(new RoundRectangle2D.Double(cx - capWidth / 2, top, capWidth, capHeight, capHeight / 2, capHeight / 2));
        double cy = top + capHeight + radius * 0.95;
        g.setColor(color);
        g.fill(new Ellipse2D.Double(cx - radius, cy - radius, 2 * radius, 2 * radius));
        g.setColor(color == GOLD ? LIGHT_GOLD : color.darker());
        g.setStroke(new BasicStroke((float) (radius * 0.12)));
        g.draw(new Arc2D.Double(cx - radius * 0.98, cy - radius * 0.35, radius * 1.96, radius * 0.7, 180, 180,
                Arc2D.OPEN));
        g.setColor(new Color(255, 255, 255, 190));
        g.fill(new Ellipse2D.Double(cx - radius * 0.55, cy - radius * 0.6, radius * 0.38, radius * 0.3));
    }

    /** Two holly leaves and three berries where the garland is pinned, at (x, y). */
    private static void holly(Graphics2D g, double x, double y, double mm) {
        g.setColor(GREEN);
        g.fill(garlandLeaf(x, y, -1, mm));
        g.fill(garlandLeaf(x, y, 1, mm));
        g.setColor(DARK_RED);
        double r = 1.3 * mm;
        g.fill(new Ellipse2D.Double(x - r - 1.1 * mm, y + 0.4 * mm, 2 * r, 2 * r));
        g.fill(new Ellipse2D.Double(x - r + 1.1 * mm, y + 0.4 * mm, 2 * r, 2 * r));
        g.setColor(RED);
        g.fill(new Ellipse2D.Double(x - r, y + 1.8 * mm, 2 * r, 2 * r));
    }

    /** A smooth leaf of the garland's holly, from (x, y) towards one side. */
    private static Path2D garlandLeaf(double x, double y, int side, double mm) {
        Path2D.Double p = new Path2D.Double();
        double length = 7 * mm;
        p.moveTo(x, y + mm);
        p.quadTo(x + side * length * 0.5, y - 2.4 * mm, x + side * length, y + 0.6 * mm);
        p.quadTo(x + side * length * 0.5, y + 4.6 * mm, x, y + mm);
        p.closePath();
        return p;
    }

    /** A holly leaf from (x, y) towards one side, with the scalloped edge of real holly. */
    private static Path2D hollyLeaf(double x, double y, int side, double length, double width, double tilt) {
        Path2D.Double p = new Path2D.Double();
        int lobes = 3;
        p.moveTo(x, y);
        for (int i = 1; i <= lobes; i++) {
            double t = (double) i / lobes;
            double px = x + side * length * t;
            double py = y - width * 0.5 * Math.sin(Math.PI * t) + tilt * length * t;
            double cxp = x + side * length * (t - 0.5 / lobes);
            double cyp = y - width * 0.15 + tilt * length * (t - 0.5 / lobes);
            p.quadTo(cxp, cyp, px, py);
        }
        for (int i = lobes - 1; i >= 0; i--) {
            double t = (double) i / lobes;
            double px = x + side * length * t;
            double py = y + width * 0.5 * Math.sin(Math.PI * t) + tilt * length * t;
            double cxp = x + side * length * (t + 0.5 / lobes);
            double cyp = y + width * 0.15 + tilt * length * (t + 0.5 / lobes);
            p.quadTo(cxp, cyp, px, py);
        }
        p.closePath();
        return p;
    }

    /** A fir tree of three tiers whose trunk stands on (x, base). */
    private static void fir(Graphics2D g, double x, double base, double height, Color colour) {
        double trunk = height * 0.14;
        g.setColor(TRUNK);
        g.fill(new Rectangle2D.Double(x - height * 0.05, base - trunk, height * 0.1, trunk));
        double crown = height - trunk;
        double half = height * 0.32;
        g.setColor(colour);
        for (int i = 0; i < 3; i++) {
            double top = base - height + crown * 0.26 * i;
            g.fill(tier(x, top, half * (0.6 + 0.2 * i), crown * 0.48));
        }
    }

    /** A snowman standing on (x, base): three balls, a scarf, a top hat, a carrot nose and twig arms. */
    private static void snowman(Graphics2D g, double x, double base, double mm) {
        double[] diameters = {7.5, 5.2, 3.6};
        double[] centres = new double[3];
        double bottom = base;
        g.setStroke(new BasicStroke((float) (0.35 * mm)));
        for (int i = 0; i < 3; i++) {
            double r = diameters[i] * mm / 1.6;
            double cy = bottom - r;
            centres[i] = cy;
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Double(x - r, cy - r, 2 * r, 2 * r));
            g.setColor(OUTLINE);
            g.draw(new Ellipse2D.Double(x - r, cy - r, 2 * r, 2 * r));
            bottom = cy - r * 0.75;
        }
        double head = centres[2];
        double headR = diameters[2] * mm / 1.6;
        // Scarf
        g.setColor(RED);
        g.fill(new RoundRectangle2D.Double(x - headR * 1.05, head + headR * 0.7, headR * 2.1, 1.1 * mm, mm, mm));
        g.fill(new Rectangle2D.Double(x + headR * 0.3, head + headR * 0.9, 1.1 * mm, 3.2 * mm));
        // Hat with a red band
        double brim = head - headR * 0.95;
        g.setColor(PINE);
        g.fill(new Rectangle2D.Double(x - headR * 1.1, brim, headR * 2.2, 0.8 * mm));
        g.fill(new Rectangle2D.Double(x - headR * 0.7, brim - 3.4 * mm, headR * 1.4, 3.4 * mm));
        g.setColor(RED);
        g.fill(new Rectangle2D.Double(x - headR * 0.7, brim - 1.2 * mm, headR * 1.4, 0.6 * mm));
        // Eyes and buttons
        g.setColor(PINE);
        double eye = 0.5 * mm;
        g.fill(new Ellipse2D.Double(x - 0.9 * mm - eye / 2, head - 0.6 * mm, eye, eye));
        g.fill(new Ellipse2D.Double(x + 0.9 * mm - eye / 2, head - 0.6 * mm, eye, eye));
        for (int i = 0; i < 3; i++) {
            g.fill(new Ellipse2D.Double(x - eye / 2, centres[1] - 1.2 * mm + i * 1.3 * mm, eye, eye));
        }
        // Carrot nose
        g.setColor(new Color(0xE67E22));
        Path2D.Double nose = new Path2D.Double();
        nose.moveTo(x, head + 0.1 * mm);
        nose.lineTo(x + 2.6 * mm, head + 0.5 * mm);
        nose.lineTo(x, head + 0.8 * mm);
        nose.closePath();
        g.fill(nose);
        // Twig arms
        g.setColor(TRUNK);
        g.setStroke(new BasicStroke((float) (0.4 * mm), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double body = centres[1];
        g.draw(new Line2D.Double(x - 2.8 * mm, body - 0.4 * mm, x - 6.5 * mm, body - 3 * mm));
        g.draw(new Line2D.Double(x + 2.8 * mm, body - 0.4 * mm, x + 6.5 * mm, body - 2.6 * mm));
    }

    /** A wrapped present standing on (x, base), its left edge at x: paper, lid, ribbon and bow. */
    private static void present(Graphics2D g, double x, double base, double width, double height, Color paper,
                                Color ribbon, double mm) {
        g.setColor(paper);
        g.fill(new Rectangle2D.Double(x, base - height, width, height));
        g.setColor(paper.darker());
        g.fill(new Rectangle2D.Double(x - 0.4 * mm, base - height, width + 0.8 * mm, height * 0.22));
        g.setColor(ribbon);
        double band = Math.max(0.9 * mm, width * 0.14);
        g.fill(new Rectangle2D.Double(x + width / 2 - band / 2, base - height, band, height));
        g.fill(new Rectangle2D.Double(x - 0.4 * mm, base - height * 0.62, width + 0.8 * mm, band * 0.8));
        double bow = band * 1.4;
        g.fill(new Ellipse2D.Double(x + width / 2 - bow * 1.1, base - height - bow * 0.8, bow, bow * 0.8));
        g.fill(new Ellipse2D.Double(x + width / 2 + bow * 0.1, base - height - bow * 0.8, bow, bow * 0.8));
    }
}
