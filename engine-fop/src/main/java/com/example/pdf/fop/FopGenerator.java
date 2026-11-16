package com.example.pdf.fop;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.util.Objects;

import javax.xml.transform.Templates;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.sax.SAXResult;
import javax.xml.transform.stream.StreamSource;

import org.apache.fop.apps.FOUserAgent;
import org.apache.fop.apps.Fop;
import org.apache.fop.apps.FopConfParser;
import org.apache.fop.apps.FopFactory;
import org.apache.fop.apps.FopFactoryBuilder;
import org.apache.fop.apps.MimeConstants;
import org.apache.fop.apps.io.ResourceResolverFactory;
import org.apache.xmlgraphics.io.Resource;
import org.apache.xmlgraphics.io.ResourceResolver;

import com.example.pdf.model.PdfGenerator;
import com.example.pdf.model.SalesReport;

/**
 * The classic XSL-FO pipeline: the report as XML, an XSLT stylesheet that turns it into XSL-FO, and Apache FOP
 * that lays the FO document out as PDF.
 *
 * <p>The {@link FopFactory} (fonts, configuration, image cache) and the compiled stylesheet are expensive and
 * thread-safe, so they are built once; each document only gets a new user agent and a new transformer.
 */
public final class FopGenerator implements PdfGenerator {

    /** Which text-shaping features FOP applies. */
    public enum Variant {
        /** FOP's default: complex-script features on (shaping for Arabic, Indic and similar scripts). */
        DEFAULT,
        /** Complex-script features off, which Latin, Greek and Cyrillic text does not need. */
        NO_COMPLEX_SCRIPTS
    }

    private final FopFactory fopFactory;
    private final Templates stylesheet;

    public FopGenerator() throws Exception {
        this(Variant.DEFAULT);
    }

    public FopGenerator(Variant variant) throws Exception {
        ResourceResolverFactory.SchemeAwareResourceResolverBuilder resolvers =
                ResourceResolverFactory.createSchemeAwareResourceResolverBuilder(
                        ResourceResolverFactory.createDefaultResourceResolver());
        resolvers.registerResourceResolverForScheme("classpath", new ClasspathResolver());
        try (InputStream config = resource("fop.xconf")) {
            FopFactoryBuilder builder = new FopConfParser(config, URI.create("classpath:/"), resolvers.build())
                    .getFopFactoryBuilder();
            if (variant == Variant.NO_COMPLEX_SCRIPTS) {
                builder.setComplexScriptFeatures(false);
            }
            fopFactory = builder.build();
        }
        try (InputStream xsl = resource("report.xsl")) {
            stylesheet = TransformerFactory.newInstance().newTemplates(new StreamSource(xsl));
        }
    }

    @Override
    public String name() {
        return "fop";
    }

    @Override
    public void generate(SalesReport report, OutputStream out) throws Exception {
        // The metadata travels inside the FO document as XMP (see report.xsl), not through the user agent
        FOUserAgent agent = fopFactory.newFOUserAgent();
        Fop fop = fopFactory.newFop(MimeConstants.MIME_PDF, agent, out);
        Transformer transformer = stylesheet.newTransformer();
        transformer.transform(new StreamSource(new ByteArrayInputStream(ReportXml.write(report))),
                new SAXResult(fop.getDefaultHandler()));
    }

    private static InputStream resource(String name) {
        return Objects.requireNonNull(FopGenerator.class.getResourceAsStream(name), name);
    }

    /** Serves {@code classpath:com/example/...} locations, used by the font declarations of {@code fop.xconf}. */
    private static final class ClasspathResolver implements ResourceResolver {

        @Override
        public Resource getResource(URI uri) throws IOException {
            String path = uri.getSchemeSpecificPart().replaceFirst("^/+", "");
            InputStream in = FopGenerator.class.getClassLoader().getResourceAsStream(path);
            if (in == null) {
                throw new IOException("not on the classpath: " + uri);
            }
            return new Resource(in);
        }

        @Override
        public OutputStream getOutputStream(URI uri) throws IOException {
            throw new IOException("read-only scheme: " + uri);
        }
    }
}
