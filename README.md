# ¿Tu sistema genera ficheros PDF? Te mostramos las últimas opciones que existen

Casi todas las aplicaciones de empresa acaban generando PDF: facturas, informes, certificados, contratos. En Java hay al menos nueve formas serias de hacerlo, y elegir mal sale caro: una licencia AGPL que obliga a publicar tu código, un motor que no sabe repetir la cabecera de una tabla, un servidor que tarda un segundo por documento o un PDF que no pasa la validación de accesibilidad. Este tutorial genera **el mismo informe complejo con nueve tecnologías**, el de ventas de una campaña de Navidad, comprueba con pruebas automáticas que todas cumplen el mismo diseño y las mide con microbenchmarks JMH. Presta especial atención a los motores que convierten **HTML y CSS en PDF**, que permiten maquetar con las herramientas web de siempre en lugar de aprender una API de dibujo específica para PDF.

![Cinco familias de motores llegan al mismo PDF desde los mismos datos](docs/img/overview.svg)

**Stack:** Java 25 · Apache PDFBox 3.0.8 · OpenPDF 3.0.5 · iText Core 9.8.0 · OpenHTMLtoPDF 1.1.112 · Flying Saucer 10.7.0 · Playwright 1.64.0 · JasperReports 7.1.1 · DynamicReports 6.20.1 · Apache FOP 2.12 · Thymeleaf 3.1.7.RELEASE · JMH 1.37 · veraPDF 1.30.4 · JUnit 6.1.3

## 1. Qué aprenderás

1. Las cinco familias de generadores de PDF en Java y qué trabajo te ahorra o te deja cada una.
2. Cómo maquetar un PDF con HTML y CSS: qué parte de CSS entiende cada motor y qué extensiones propias necesita.
3. Qué cuesta en código, en tiempo y en memoria el mismo informe con cada tecnología.
4. Qué motores producen PDF/A (archivo) y PDF/UA (accesibilidad) válidos, comprobado con veraPDF.
5. Qué opciones son gratuitas, cuáles exigen licencia comercial y qué condiciones impone la AGPL.
6. Cómo verificar el diseño de un PDF con pruebas automáticas: contrato de contenido, instantáneas visuales y validación de estándares.
7. Qué opciones avanzadas de cada biblioteca cambian el tiempo, la memoria o el tamaño, medidas una a una.
8. Qué herramientas visuales tiene cada tecnología y cómo ha evolucionado su uso en los últimos diez años.

El recorrido va de la teoría (qué hace difícil generar un PDF) al informe de prueba, y luego a cada tecnología, de la de más bajo nivel a la más declarativa. Siguen los resultados medidos con una guía de decisión, las configuraciones avanzadas, las herramientas visuales y el uso de cada librería.

## 2. Conceptos básicos

### 2.1 Por qué generar un PDF no es imprimir texto

Un PDF es una lista de páginas de tamaño fijo, y cada página es una secuencia de órdenes de dibujo: «pon este texto con esta fuente en la posición (x, y)», «rellena este rectángulo». No hay párrafos, tablas ni flujo: el texto no se recoloca si la página cambia. Todo lo que en un procesador de textos parece automático lo tiene que resolver alguien antes de escribir el fichero:

- **Partir las líneas** de un párrafo según el ancho disponible y la métrica de cada letra, y justificarlas.
- **Paginar**: decidir qué cabe en una página, no partir una fila de tabla por la mitad y repetir la cabecera de la tabla en la página siguiente.
- **Numerar**: «Página 3 de 12» exige conocer el total antes de terminar, y un índice exige saber en qué página empieza cada sección antes de haberla escrito. Ambas cosas obligan a hacer dos pasadas o a reservar huecos y rellenarlos al final.
- **Embeber las fuentes**: las 14 fuentes estándar de PDF no están embebidas y solo cubren el alfabeto latino básico; un nombre griego o cirílico necesita una fuente propia, embebida y con su tabla de correspondencia a Unicode para que el texto se pueda copiar y buscar.

La diferencia entre las tecnologías de este tutorial es **quién hace ese trabajo**: tu código, la biblioteca o un motor de maquetación.

### 2.2 Cinco familias

| Familia | Tecnologías | Cómo describes el documento | Quién maqueta |
|---|---|---|---|
| Dibujo de bajo nivel | Apache PDFBox | Coordenadas, fuentes y colores | Tu código |
| API de documento | OpenPDF, iText | Objetos `Paragraph`, `Table`, `Cell` en Java | La biblioteca, con eventos para cabeceras y pies |
| HTML y CSS | OpenHTMLtoPDF, Flying Saucer, Chromium | Una plantilla HTML y una hoja de estilos de impresión | Un motor de maquetación CSS |
| Plantillas de informe | JasperReports, DynamicReports | Bandas (título, cabecera de grupo, detalle, pie) en JRXML o en Java | El motor de informes |
| XSL-FO | Apache FOP | XML de datos transformado con XSLT en objetos de formato | El procesador XSL-FO |

Las familias HTML y XSL-FO separan el contenido del diseño con un lenguaje declarativo; las de API de documento y bajo nivel lo mezclan con el código Java; las de informes están pensadas para datos tabulares agrupados y totalizados.

### 2.3 HTML y CSS para papel

CSS tiene un módulo para medios paginados, [CSS Paged Media](https://www.w3.org/TR/css-page-3/), que describe la página en lugar de la ventana del navegador. Es lo que permite maquetar un informe en HTML sin dibujar nada a mano:

- `@page { size: A4; margin: ... }` fija el tamaño y los márgenes de la página.
- Las **cajas de margen** (`@top-left`, `@bottom-right`...) dentro de `@page` reciben la cabecera y el pie, con contadores: `content: "Page " counter(page) " of " counter(pages)`.
- Las **páginas con nombre** (`@page wide { size: A4 landscape; }` y `page: wide` en un elemento) cambian la orientación o los márgenes de una parte del documento.
- `target-counter(attr(href), page)` escribe la página en la que está el destino de un enlace: el índice se numera solo.
- `page-break-before`, `page-break-inside: avoid` y `display: table-header-group` controlan los saltos y repiten la cabecera de las tablas.

El soporte varía mucho. OpenHTMLtoPDF y Flying Saucer implementan CSS 2.1 más una buena parte de Paged Media, pero **no flexbox ni grid**, y añaden propiedades propias con el prefijo `-fs-`. Chromium implementa todo el CSS moderno, pero no `target-counter`. La hoja de estilos del tutorial se limita a lo que comparten los tres, y las diferencias se explican en la sección de cada motor.

### 2.4 PDF/A, PDF/UA y por qué importan ahora

- **PDF/A** (ISO 19005) es el PDF para archivo a largo plazo: todas las fuentes embebidas, colores con perfil ICC, metadatos XMP y nada que dependa del exterior. Lo exigen muchas administraciones y archivos legales. Tiene niveles: `b` (aspecto visual), `u` (además, texto Unicode extraíble) y `a` (además, documento etiquetado y accesible).
- **PDF/UA** (ISO 14289) es el PDF accesible: un árbol de estructura que dice qué es un título, una tabla o una lista, en qué orden se lee el texto, el texto alternativo de cada imagen y qué es decoración (cabeceras y pies). Un lector de pantalla depende de él.

Desde el 28 de junio de 2025, la [Ley Europea de Accesibilidad](https://eur-lex.europa.eu/eli/dir/2019/882/oj) (Directiva (UE) 2019/882) obliga a que muchos productos y servicios dirigidos al consumidor, como la banca o el comercio electrónico, sean accesibles, y eso incluye los documentos que entregan. Generar PDF etiquetado ha pasado de ser un detalle a ser un requisito, y no todos los motores saben hacerlo. Las pruebas de este tutorial validan los dos estándares con [veraPDF](https://verapdf.org/), el validador de referencia de la PDF Association.

### 2.5 Gratis o de pago

| Tecnología | Licencia | Qué implica |
|---|---|---|
| Apache PDFBox | Apache 2.0 | Libre para cualquier uso, también comercial |
| OpenPDF | LGPL 2.1 o MPL 2.0 | Libre; las modificaciones de la propia biblioteca se publican |
| iText Core | AGPL 3.0 o licencia comercial | Gratis solo si tu aplicación también se publica como AGPL, incluido el uso como servicio en red; si no, licencia comercial de iText (empresa del grupo Apryse) |
| OpenHTMLtoPDF | LGPL 2.1 o posterior | Libre, con las condiciones de la LGPL |
| Flying Saucer | LGPL 2.1 o posterior | Libre, con las condiciones de la LGPL |
| Chromium con Playwright | Apache 2.0 (Playwright), BSD y otras (Chromium) | Libre; el navegador se distribuye aparte |
| JasperReports Library | LGPL 3.0 | Libre; JasperReports Server y Jaspersoft Studio Professional son productos de pago |
| DynamicReports | LGPL 3.0 | Libre |
| Apache FOP | Apache 2.0 | Libre para cualquier uso |

Además de iText con licencia comercial, existen productos de pago que no se miden aquí: **Aspose.PDF for Java** (API de documento), **PDFreactor** (motor HTML a PDF para la JVM, con uno de los soportes más completos de CSS Paged Media) y **Prince** (programa independiente de HTML a PDF con bibliotecas de integración para Java). Muchas licencias comerciales prohíben publicar benchmarks sin permiso, y una versión de evaluación con marca de agua no es una medida justa; por eso el tutorial se limita a las opciones que cualquiera puede ejecutar.

## 3. Glosario

| Término | Definición |
|---|---|
| Artefacto | Contenido decorativo (cabeceras, pies, fondos) marcado para que el lector de pantalla lo ignore. |
| Caja de margen | Zona del margen de la página (`@top-left`, `@bottom-right`...) donde CSS coloca cabeceras y pies. |
| CSS Paged Media | Módulo de CSS para documentos paginados: tamaño de página, márgenes, contadores y saltos. |
| Deflate | Algoritmo de compresión de los flujos de un PDF; su nivel, de 0 a 9, cambia tiempo por tamaño. |
| Fuente Type 0 | Fuente compuesta de PDF que codifica cada carácter con dos bytes: la forma de usar texto Unicode con una fuente embebida. |
| GSUB | Tabla OpenType de sustitución de glifos: ligaduras como «fi» y la forma de las letras en escrituras como el árabe. |
| Identity-H | Codificación de una fuente Type 0 en la que cada código es directamente el número de glifo. |
| JMH | Java Microbenchmark Harness: la herramienta de OpenJDK para medir código Java evitando los errores típicos (calentamiento, eliminación de código muerto). |
| JRXML | Formato XML de las plantillas de JasperReports. |
| Página con nombre | Regla `@page nombre` que se aplica a los elementos con `page: nombre`, por ejemplo una página apaisada. |
| PDF/A | Norma ISO 19005 de PDF para archivo a largo plazo. |
| PDF/UA | Norma ISO 14289 de PDF accesible. |
| PDF etiquetado | PDF con árbol de estructura: la base de la accesibilidad. |
| Subconjunto de fuente | Fuente embebida con solo los glifos que usa el documento, para que el fichero pese menos. |
| veraPDF | Validador de referencia de PDF/A y PDF/UA, de la PDF Association. |
| XMP | Formato XML de metadatos que PDF/A exige junto al diccionario de información del documento. |
| XSL-FO | Lenguaje XML del W3C que describe páginas, bloques y tablas para paginar un documento. |

## 4. Requisitos

| Herramienta | Versión | Para qué |
|---|---|---|
| Java | 25 o posterior | Compilar y ejecutar todo el proyecto (las medidas de este tutorial se tomaron con Java 27) |
| Maven | 3.9 o posterior | Construir los módulos y lanzar las pruebas |
| JBang | 0.142 o posterior | Los scripts `samples` y `benchmark` |
| Conexión a Internet | La primera vez, y para `popularity` | Dependencias de Maven Central, el repositorio de Jaspersoft, los navegadores de Playwright y la API de Stack Exchange |

La primera ejecución de `engine-chromium` descarga los navegadores de Playwright en la caché del usuario (`ms-playwright`); Chromium y su versión sin interfaz ocupan unos 700 MB. Los módulos de JasperReports y DynamicReports declaran el repositorio Maven de Jaspersoft porque su exportador a PDF depende de un fork de OpenPDF que solo se publica allí.

## 5. Estructura del proyecto

```text
pom.xml                      # parent: modules, shared versions, the JMH annotation processor
report-model/                # what every engine renders
  src/main/java/.../model/
    PdfGenerator.java        # the interface every engine implements
    SampleData.java          # deterministic report data (fixed seed)
    ReportText.java          # every fixed text of the report
    ReportAssets.java        # fonts, logo and the Christmas decorations with their printed size
    Formats.java             # money, dates and numbers, independent of the machine locale
    ChartRenderer.java       # the bar chart, rendered once with JFreeChart
  src/main/resources/.../model/
    customers.csv            # customer names in Latin, Greek and Cyrillic scripts
    fonts/                   # Noto Sans and its licence, OFL.txt (SIL Open Font License)
    images/                  # logo.png (transparent) and the opaque Christmas drawings:
                             # band.png, garland.png, scene.png, holly.png, tree.png
report-html/                 # shared by the three HTML engines
  src/main/java/.../html/HtmlReport.java
  src/main/resources/.../html/
    report.html              # Thymeleaf template
    report.css               # print stylesheet: @page, margin boxes, named pages
pdf-test-kit/                # the design tests and benchmarks every engine inherits
  src/main/java/.../testkit/
    PdfGeneratorDesignTest.java  # base JUnit class: contract, large report, snapshots, standards
    DesignContract.java      # what the PDF must contain
    PdfFacts.java            # reads text, fonts, links and outline back with PDFBox
    VisualSnapshots.java     # page images compared with the approved ones
    Conformance.java         # veraPDF: PDF/A and PDF/UA-1
    GeneratorBenchmark.java  # base JMH class: warm and coldStart
    Variants.java            # checks that an alternative configuration keeps the design
engine-pdfbox/               # one module per engine, each with its own classpath
engine-openpdf/
engine-itext/
engine-openhtmltopdf/
engine-flying-saucer/
engine-chromium/
engine-jasperreports/
  src/main/resources/
    jasperreports_extension.properties  # registers fonts.xml: Noto Sans for the PDF exporter
    .../jasperreports/       # Book.jrxml and one part per section: Cover.jrxml, Contents.jrxml,
                             # Summary.jrxml, Regions.jrxml, Detail.jrxml, Matrix.jrxml, Notes.jrxml
engine-dynamicreports/
  src/main/resources/
    jasperreports_extension.properties  # the same font extension, for JasperReports 6
    jasperreports.properties # default font: Noto Sans instead of the never-embedded Helvetica
engine-fop/                  # report.xsl and fop.xconf in src/main/resources
  src/test/java/.../         # <Engine>DesignTest, <Engine>VariantsTest and <Engine>Benchmark
  src/test/resources/snapshots/  # approved page images
jbang/
  Samples.java               # jbang samples: PDFs, page images and summary table
  Benchmark.java             # jbang benchmark: JMH in each module's classpath, with --variants
  Popularity.java            # jbang popularity: Stack Overflow questions per library and year
  Charts.java                # jbang charts: the SVG charts, from the result tables
  Artwork.java               # jbang artwork: draws the logo and the Christmas decorations with Java 2D
docs/
  samples/                   # the PDF of every engine
  img/                       # diagrams, page sheets, side-by-side pages and charts/
  charts/labels-es.tsv       # the texts of the charts, in the language of the tutorial
  results/                   # design.md, benchmarks.md, variants.md and popularity.csv
```

## 6. El informe de prueba y cómo se verifica

Todas las tecnologías generan el mismo **informe de ventas de la campaña de Navidad** de una empresa ficticia de adornos navideños, con datos pseudoaleatorios de semilla fija: el mismo número de líneas produce siempre el mismo informe. Es un documento pensado para encontrar los límites de cada motor:

- **Portada** a sangre, sin márgenes:
  - una banda con un cielo nevado de fondo y, encima, un logo PNG con transparencia y el nombre de la empresa;
  - una guirnalda de bolas y acebo colgando de la banda;
  - un paisaje de invierno apoyado en el borde inferior de la página;
  - una felicitación navideña.
- **Índice** con el número de página de cada sección, cada entrada enlazada a su sección.
- **Cabecera y pie** en todas las páginas menos en la portada, con «Page X of Y».
- **Títulos de sección** con una ramita de acebo sobre la línea que los subraya.
- **Resumen** con párrafos justificados, cuatro tarjetas de indicadores con esquinas redondeadas y un recuadro destacado.
- **Gráfico de barras** (el mismo PNG para todos) y una tabla por región.
- **Detalle de facturas** de varias páginas: cabecera de columnas repetida en cada página, filas alternas sombreadas, una fila de grupo por región con su subtotal y un total general. Ninguna fila se parte entre dos páginas.
- **Una página apaisada** con la matriz de ventas de diez productos en doce meses.
- **Texto en varios alfabetos**: clientes como «Juguetería Núñez», «Łódź Gwiazdka Ltd.», «Δέλτα Χριστούγεννα» o «Москва Ёлка Импорт», productos como «Star tree topper Ø 25 cm» y una línea con comillas tipográficas, rayas, «½», «mm²» y «°C».
- **Un árbol de Navidad decorado** al final de las notas.
- **Fuente Noto Sans embebida**, marcadores, metadatos e idioma del documento.

Los dibujos navideños (la banda, la guirnalda, el paisaje, el acebo y el árbol) son decoración, y eso también se comprueba. Todos son PNG opacos, sin canal alfa, así que valen en cualquier nivel de PDF/A; `ReportAssetsTest` lo verifica. Los tres motores que validan PDF/UA (OpenHTMLtoPDF, iText y FOP) los marcan como artefactos para que el lector de pantalla los ignore, y veraPDF confirma que no rompen la validación. `ReportAssets.Decoration` declara cada dibujo con su fichero y su tamaño impreso en milímetros, para que los nueve motores lo coloquen igual. Los dibuja con Java 2D el script `jbang artwork`, que escribe los PNG en `report-model`; para cambiar un dibujo se edita el script y se aprueban de nuevo las instantáneas.

El contenido del informe está en inglés: el código y los textos que genera están en inglés en todo el repositorio, y el informe también prueba fechas e importes con formato fijo, independiente del idioma del equipo.

![Las nueve páginas del informe navideño generado con OpenHTMLtoPDF](docs/img/pages/openhtmltopdf.png)

### 6.1 El contrato de diseño

Cada motor implementa la misma interfaz, `PdfGenerator`, y su módulo de pruebas extiende una única clase, `PdfGeneratorDesignTest`, que le aplica las mismas comprobaciones:

![Cada motor pasa por el mismo contrato, las instantáneas, veraPDF y JMH](docs/img/verification.svg)

- **El contrato de diseño** (`DesignContract`) relee el PDF con PDFBox y comprueba lo que un humano revisaría:
  - páginas A4 y la matriz en apaisado;
  - la portada con su felicitación y sin pie;
  - «Page N of M» correcto en cada página;
  - el número de página de cada entrada del índice igual a la página real de la sección;
  - las cien facturas presentes una sola vez y en orden;
  - la cabecera de columnas en cada página de la tabla;
  - subtotales, totales y nombres de clientes en sus alfabetos;
  - fuentes embebidas, imágenes, enlaces, marcadores, título, autor e idioma.
- **El informe grande** repite las comprobaciones de filas y numeración con 1.000 líneas, unas treinta páginas. Una fila perdida o duplicada en un salto de página aparece aquí.
- **Las instantáneas visuales** convierten cada página en imagen y la comparan con la que una persona aprobó. Así detectan lo que el texto no ve, como una columna que se sale de la página o un título blanco sobre fondo blanco. Se aprueban de nuevo con `-Dsnapshots.update=true`.
- **veraPDF** valida el PDF/A que declare el documento y siempre el PDF/UA-1. Cada motor declara qué espera (`expectedStandards`), de modo que la prueba documenta lo que la biblioteca consigue y falla si cambia.

Las comprobaciones son «suaves»: un documento con varios problemas los muestra todos a la vez, en lugar de pararse en el primero.

```java
        SoftAssertions soft = new SoftAssertions();
        pages(soft, pdf, report);
        cover(soft, pdf, report);
        headersAndFooters(soft, pdf, report);
        contents(soft, pdf);
```

Un carácter que la fuente no tiene no rompe el motor: OpenHTMLtoPDF, por ejemplo, imprime `#` en su lugar sin avisar. Por eso una prueba del modelo comprueba, antes de generar ningún PDF, que Noto Sans cubre cada carácter del informe (`ReportAssetsTest`). Noto Sans no tiene `≥`, por ejemplo, y el informe no lo usa.

## 7. Las tecnologías, una a una

Las secciones van de la de más bajo nivel a la más declarativa. Cada una cuenta cómo se usa la biblioteca, qué cuesta reproducir el diseño y qué estándares consigue; las cifras comparadas están en los resultados, al final.

### 7.1 Apache PDFBox: dibujar a mano

PDFBox es la biblioteca de bajo nivel de la fundación Apache: lee, modifica y escribe PDF, pero no maqueta. Escribe un texto en la posición que se le indica y nada más. El generador implementa por su cuenta lo que en las demás tecnologías viene hecho:

- `Paragraphs` parte las líneas y justifica.
- `TableWriter` calcula alturas de fila, salta de página sin partir filas y repite la cabecera.
- `Canvas` lleva el cursor vertical.

El índice y el pie «Page X of Y» se resuelven con una segunda pasada: la página del índice se crea vacía y se rellena al final, cuando ya se conoce la página de cada sección.

Justificar tiene su trampa. El operador de PDF para separar palabras solo actúa sobre el espacio de un byte, y con fuentes Unicode no hace nada:

```java
    /**
     * Spreads the free space between the words. The word-spacing operator of PDF ({@code Tw}) only widens the
     * single-byte space character, so it has no effect with Type 0 fonts: each word is placed on its own.
     */
```

**La trampa más cara está en las fuentes.** PDFBox 3 aplica la tabla GSUB de la fuente a cada texto que escribe, y lo implementa con expresiones regulares que construye en cada llamada. Como el texto justificado se escribe palabra a palabra, el coste se multiplica. La prueba `GlyphSubstitutionCostTest` mide la memoria reservada por documento con y sin GSUB:

```java
        long with = allocatedPerDocument(new PdfBoxGenerator(true), report);
        long without = allocatedPerDocument(new PdfBoxGenerator(false), report);
```

En la máquina del tutorial reserva **216 MB por documento con GSUB y 30 MB sin él**. El generador procesa las tres fuentes una sola vez, en el constructor, y desactiva GSUB. Es seguro para alfabetos latinos, griegos y cirílicos, pero no para el árabe o las escrituras índicas, que necesitan esas sustituciones para dibujarse bien:

```java
                TrueTypeFont font = new TTFParser().parse(new RandomAccessReadBuffer(ReportAssets.font(style)));
                font.setEnableGsub(glyphSubstitution);
```

PDF/A-2U también se consigue a mano (`PdfAMetadata`): los mismos metadatos en el diccionario de información y en XMP, la identificación PDF/A y un *output intent* con el perfil sRGB que trae el propio JDK. PDF/UA exigiría construir el árbol de estructura etiqueta a etiqueta, y el generador no lo hace.

### 7.2 OpenPDF: la API de documento libre

OpenPDF es el fork libre de iText 4, la última versión LGPL de iText. Ofrece objetos `Document`, `Paragraph` y `PdfPTable`. La tabla repite su cabecera en cada página con una línea y no parte filas:

```java
        table.setHeaderRows(1);
```

Las cabeceras, los pies y el total de páginas se dibujan en un *page event*. «Page X of Y» y los números del índice usan un `PdfTemplate`: un hueco que se coloca vacío en la página y se rellena al cerrar el documento (`PageFurniture`).

La versión 3 cambió los paquetes de `com.lowagie` a `org.openpdf`, así que el código de ejemplo antiguo no compila tal cual. Conseguir PDF/A-2U válido tiene tres trampas:

- **«/SMask key is not allowed».** El comprobador de OpenPDF prohíbe la transparencia en todos los niveles de PDF/A, aunque PDF/A-2 la permite. Por eso los dibujos navideños son PNG opacos, y el logo, que es transparente, se aplana sobre el verde de la banda al cargarlo:

```java
        Image logo = Image.getInstance(ImageIO.read(new ByteArrayInputStream(ReportAssets.logoPng())), Theme.PINE);
```

- **CIDSet incompleto.** veraPDF rechaza el CIDSet que OpenPDF escribe para las fuentes reducidas a subconjunto. Solo lo exige PDF/A-1, así que se desactiva con `setIncludeCidSet(false)`.
- **Enlaces sin la marca de impresión** que exige PDF/A. Las anotaciones se crean a mano con `PdfAnnotation.FLAGS_PRINT`.

Hay otra trampa que no rompe el documento pero sí la búsqueda: `org.openpdf.text.List` escribe la primera letra de cada elemento en una operación de texto aparte, y el texto extraído dice «S ource». Las viñetas son una tabla de dos columnas. OpenPDF solo ofrece etiquetado manual, así que el documento no es PDF/UA.

### 7.3 iText Core: la API de documento comercial

iText 9 es la evolución de la misma familia, con una API de *layout* más moderna (`Document`, `Table`, `Cell`). Es la única API de documento de este tutorial que **etiqueta sola**: una vez marcado el documento como etiquetado, cada párrafo, tabla, lista e imagen recibe su elemento de estructura. Con eso consigue a la vez PDF/A-2A y PDF/UA-1:

```java
            PdfWriter writer = new PdfWriter(out, new WriterProperties().setFullCompressionMode(true)
                    .addPdfUaXmpMetadata(PdfUAConformance.PDF_UA_1));
            pdf = new PdfADocument(writer, PdfAConformance.PDF_A_2A, intent);
            pdf.setTagged();
```

El generador solo tiene que marcar las decoraciones como artefactos y dar texto alternativo a imágenes y enlaces. Sus trampas:

- **El índice al final del documento y la matriz en una página vertical.** Con `immediateFlush=false`, el contenido pendiente se dibuja después por número de página. Además, la página de un salto se crea de forma perezosa. La solución es leer el número de página después del primer contenido de cada sección y llamar a `document.flush()` antes de mover la página del índice a su sitio con `movePage`.
- **Una celda con un `Paragraph("")` no se etiqueta,** y PDF/UA da la fila por incompleta. La celda vacía se deja sin contenido.
- **El interlineado:** `setMultipliedLeading` multiplica la altura de línea de la fuente, no su tamaño. Para igualar el CSS hace falta `setFixedLeading(tamaño * 1,45)`.
- **El peso del etiquetado:** unos 3.000 elementos de estructura llevan el fichero a 987 KB. Con `setFullCompressionMode(true)` queda en 514 KB, y PDF/A-2 lo permite. Lo que queda son sobre todo las imágenes, que ya van comprimidas.
- **Una imagen dibujada en el lienzo sin marcar rompe PDF/UA.** Los dibujos navideños se pintan con `PdfCanvas` dentro de `openTag(new CanvasArtifact())`, y el árbol de las notas, que es un `Image` del *layout*, lleva el rol `StandardRoles.ARTIFACT`. Sin eso iText los etiqueta como figuras sin texto alternativo. Cada dibujo es un único `PdfImageXObject` por documento: el acebo se incrusta una vez aunque aparezca en seis páginas.

Recuerda la licencia: AGPL o comercial.

### 7.4 HTML y CSS: una plantilla para tres motores

Los tres motores HTML usan el mismo HTML, generado por `HtmlReport` con Thymeleaf a partir de `report.html`, y la misma hoja de estilos, `report.css`. Las imágenes viajan dentro del documento como URI `data:`, así que no hace falta resolver rutas. La cabecera y el pie son cajas de margen de CSS Paged Media:

```css
    @bottom-right {
        content: "Page " counter(page) " of " counter(pages);
```

La hoja de estilos se limita a CSS 2.1 más lo que los tres motores comparten de Paged Media. Estas trampas afectan a la plantilla común:

- **El ancho de maquetación es el de la primera página.** OpenHTMLtoPDF y Flying Saucer maquetan todo el documento con un ancho y luego lo cortan en páginas. Con `@page :first { margin: 0 }` para la portada a sangre, todo el informe se maqueta a 210 mm y se sale por la derecha en las páginas con margen. La portada es una página con nombre, `@page cover`, y tanto ella como la página apaisada fijan su propio ancho (`width: 210mm`, `width: 261mm`).
- **Una caja de margen se declara una sola vez.** OpenHTMLtoPDF no combina las declaraciones de la misma caja que vienen de dos reglas `@page`: la última sustituye a la primera, y el texto se queda sin fuente. Contenido y estilo van juntos, y Thymeleaf procesa la hoja de estilos en modo CSS para escribir los textos del informe.
- **La cabecera de tabla no se repite sin una extensión.** Flying Saucer y OpenHTMLtoPDF necesitan su propiedad `-fs-table-paginate: paginate`, que los navegadores ignoran.
- **El ancho de una celda en CSS no incluye su relleno.** Con porcentajes que suman el 100 % más el relleno, los motores comprimen las columnas. Cada porcentaje es el de PDFBox menos los 3 mm de relleno.
- **XHTML no admite un `<` suelto, tampoco en un comentario CSS.** La prueba `HtmlReportTest` analiza el documento como XML, que es como lo leen Flying Saucer y OpenHTMLtoPDF.
- **Un dibujo decorativo no puede ser un `<img>`.** OpenHTMLtoPDF etiqueta toda imagen como figura (`Figure`), y PDF/UA exige texto alternativo a cada figura: con `alt=""`, la guirnalda rompía la regla 7.3-1. Los cinco dibujos navideños son fondos CSS, que OpenHTMLtoPDF marca como artefactos. `background-size` es CSS 3, pero los tres motores lo implementan:

```css
.cover-garland {
    width: 210mm;
    height: 28mm;
    background-image: url("[(${garlandPng})]");
    background-repeat: no-repeat;
    background-size: 210mm 28mm;
}
```

- **El paisaje del pie de la portada va posicionado, fuera del flujo.** Apilado debajo del texto, OpenHTMLtoPDF medía unos milímetros más de lo calculado y el paisaje saltaba a una segunda página. Con `position: absolute; bottom: 0` dentro de una portada de 296 mm (un milímetro menos que A4) se apoya en el borde inferior, ocupe lo que ocupe el texto de encima.
- **`band` no sirve como nombre de variable en Thymeleaf.** Las expresiones son OGNL, y `band` es su operador «y» a nivel de bits: `${band}` falla al procesar la plantilla. Las variables de los dibujos llevan el sufijo `Png`.

#### 7.4.1 OpenHTMLtoPDF

OpenHTMLtoPDF es un fork de Flying Saucer que dibuja con PDFBox. El fork comunitario `io.github.openhtmltopdf` sigue publicando versiones; el original, `com.openhtmltopdf`, no publica desde 2021. Su generador ocupa 77 líneas de Java: registrar las fuentes, activar los estándares y elegir la variante de la sección 11.

```java
            builder.usePdfUaAccessibility(true);
            builder.usePdfAConformance(PdfAConformance.PDFA_2_A);
            builder.useColorProfile(SRGB);
```

Convierte la estructura del HTML (títulos, tablas, listas, enlaces) en el árbol de etiquetas, así que el mismo documento pasa **PDF/A-2A y PDF/UA-1**. Para que PDF/UA acepte los enlaces del índice, el número de página va fuera del enlace, en un `span` propio: un enlace se etiqueta como un elemento alrededor de su propio texto.

Como dibuja con PDFBox, hereda su coste de GSUB. Registrar las fuentes como flujo (`useFont(() -> stream, ...)`) las procesa de nuevo en cada documento con GSUB activo: en la máquina del tutorial asigna unos 340 MB por documento. Pasarle fuentes ya procesadas con GSUB desactivado (`PDFontSupplier` sobre un `PDDocument` propio) lo deja en unos 80 MB.

#### 7.4.2 Flying Saucer

Flying Saucer es el motor de CSS 2.1 original, del que derivan OpenHTMLtoPDF y el reciente `openpdf-html`, y dibuja con OpenPDF. Comparte casi todas las trampas de la plantilla y añade las suyas:

- **No hay PDF/A.** Hereda el comprobador de OpenPDF, que rechaza el logo transparente («/SMask key is not allowed»). Aquí no se puede aplanar el logo sin cambiar la plantilla común. Activa el etiquetado (`setTagged`), pero el documento no pasa PDF/UA.
- **Texto invisible en el texto extraído.** La cabecera de la sección siguiente aparece al pie de la página anterior: se pinta recortada, sin verse, pero la búsqueda y los lectores de pantalla la encuentran. Ocurre cuando un bloque empieza justo en el borde de su caja, y lo evita `padding-top: 0.1mm`.
- **`target-counter()` solo lee el atributo `href`.** Por eso el número de página del índice va en un `span` con `href`.
- **No aplica márgenes negativos:** las tarjetas de indicadores quedan unos 3 mm más estrechas.

#### 7.4.3 Chromium con Playwright

Chromium es un navegador completo: flexbox, grid, SVG, fuentes web, todo el CSS moderno. Playwright for Java lo maneja sin interfaz y le pide que imprima con fondos, etiquetas y marcadores (`complete` es `true` en la impresión final):

```java
        return page.pdf(new Page.PdfOptions()
                .setPreferCSSPageSize(true)
                .setPrintBackground(complete)
                .setTagged(complete)
                .setOutline(complete));
```

El navegador no conoce las fuentes registradas en Java, así que el HTML las lleva dentro como `@font-face` con URI `data:`. Lo que Chromium no hace se resuelve alrededor:

- **El índice:** Chromium no implementa `target-counter()`. El generador imprime una vez, PDFBox busca la página de cada sección, un script escribe los números en el DOM y se imprime de nuevo.
- **Los metadatos:** solo escribe el título, y PDFBox añade autor, asunto y palabras clave.
- **Una primera página en blanco:** el analizador HTML5 mueve el elemento desconocido `<bookmarks>` del `<head>` al `<body>`. La hoja de estilos lo oculta.

Chromium etiqueta el PDF, pero el resultado no pasa PDF/UA-1, y no tiene modo PDF/A. El navegador se arranca una vez y se reutiliza: arrancarlo es buena parte del coste del primer documento.

### 7.5 JasperReports: plantillas de informe

JasperReports piensa en **bandas**: título, cabecera de página, cabecera de grupo, detalle (una vez por registro), pie de grupo, pie de página y resumen. Encaja de forma natural con un listado agrupado y totalizado como el detalle de facturas. Las plantillas son ficheros JRXML que se diseñan a mano o con Jaspersoft Studio.

Un informe solo tiene una orientación de página, así que el documento es un **libro** (`Book.jrxml`) con siete partes, una por sección, cada una con su JRXML. El libro numera las páginas a través de todas las partes, y el índice es una parte con evaluación diferida que se rellena al final. Cada plantilla se **compila** una vez, en el constructor del generador, o se carga ya compilada (la variante `PRECOMPILED` de las configuraciones avanzadas):

```java
    public JasperReportsGenerator(Variant variant) throws JRException, IOException {
        this.variant = variant;
        book = template("Book");
        for (String part : PARTS) {
            compiledParts.put(part.toUpperCase(Locale.ROOT) + "_REPORT", template(part));
        }
```

Compilar convierte cada expresión de la plantilla en código Java y lo pasa por el compilador. Un servicio que compila el `.jrxml` en cada petición paga ese coste cada vez, y el benchmark de arranque en frío muestra cuánto pesa. El generador solo convierte el modelo en parámetros y orígenes de datos (`JRMapCollectionDataSource`); el diseño entero está en las plantillas.

Sus trampas:

- **El exportador a PDF depende de un fork de OpenPDF** (`1.3.43.jaspersoft.2`) que no está en Maven Central. Hay que declarar el repositorio de Jaspersoft en el `pom.xml`.
- **El texto que no cabe desaparece sin aviso.** Si un elemento de texto es más bajo que su contenido, JasperReports lo descarta, y la cabecera de las tablas y el título de la portada salen en blanco. Hay que dar a los elementos la altura suficiente.
- **El título se imprime antes que la cabecera de página.** En la primera página de cada parte la cabecera sale debajo del título. Los textos del margen van en la banda `background`, y la cabecera de página solo reserva el hueco desde la página 2.
- **El formato JRXML cambió en la versión 7,** y su lector no siempre acepta lo que escribe su propio escritor: un parámetro de tipo `byte[]` (`class="[B"`) da `ClassNotFoundException`. Se declara como `java.lang.Object`.
- **Los marcadores no se recogen por defecto,** y el índice falla con un `NullPointerException`. Hay que activar `net.sf.jasperreports.print.create.bookmarks`.
- **No hay PDF etiquetado.** Durante la serie 7.0, el etiquetado completo de PDF salió de la edición libre y pasó a las extensiones de pago de Jaspersoft. Con la 7.1.1, `setTagged(true)` responde «Tagged PDF export is not supported». Sin etiquetas no hay PDF/UA ni PDF/A de nivel A; el generador declara **PDF/A-2U**, que valida.
- **Una línea no toma el color del elemento.** El color de una línea es el de su *pen*. Si el *pen* no lo declara, JasperReports usa el del estilo por defecto, no el `forecolor` del elemento, y la línea roja de los títulos salía verde. Hay que escribirlo en el *pen*: `<pen lineWidth="0.8" lineColor="#C62828"/>`.

### 7.6 DynamicReports: informes en Java sobre JasperReports

DynamicReports construye diseños de JasperReports desde una API Java fluida: sin ficheros JRXML, con columnas, grupos y subtotales declarados en código. Cada sección es un informe, y `concatenatedReport()` los une en un PDF continuando la numeración de páginas. Pero ni el total de páginas ni el índice abarcan varios informes concatenados, así que el generador rellena el documento dos veces: la primera solo para contar páginas.

```java
        concatenatedReport()
```

DynamicReports **no publica versiones desde noviembre de 2023** y depende de JasperReports 6.20.6, OpenPDF 1.3.30 y ECJ 3.21. Por eso no puede compartir classpath con JasperReports 7, y por eso vive en su propio módulo. Sus trampas:

- **JUnit 3.7 llega en el ámbito de compilación** por una cadena de dependencias antiguas: barcode4j 2.1, commons-cli 1.0, commons-lang 1.0. Surefire arranca entonces el motor JUnit Vintage, que falla junto a JUnit 6; el `pom.xml` excluye `junit:junit`. El ECJ 3.21 de JasperReports 6, en cambio, compila sin problemas en Java 25.
- **«All the fonts must be embedded: Helvetica».** DynamicReports genera elementos sin estilo propio que usan la fuente por defecto de JasperReports. `jasperreports.properties` la cambia con `net.sf.jasperreports.default.font.name`.
- **Las etiquetas de subtotal salen con el nombre de la región siguiente,** porque en el pie de grupo los campos ya leen el registro siguiente. Una variable con cálculo `FIRST`, reiniciada en cada grupo, guarda el valor correcto.
- **Pequeñas diferencias de diseño:**
  - los tamaños de letra son enteros (9,5 pt se convierte en 10 pt);
  - los marcos no tienen esquinas redondeadas;
  - en apaisado, `setPageFormat` intercambia ancho y alto por su cuenta.
- **PDF/A-1A se declara pero no valida.** El XMP que escribe JasperReports 6 no pasa veraPDF y los enlaces no llevan la marca de impresión. Además, el logo transparente rompe PDF/A-1. El generador no declara PDF/A; etiqueta el documento, pero no pasa PDF/UA.
- **La banda de título tapa el fondo.** El cielo nevado y el paisaje de la portada van en la banda de fondo (`report.background(...)`), que se pinta antes que las demás. Si la banda de título tiene su propio color de fondo, lo cubre; se quita y el logo y el nombre quedan encima del dibujo.

### 7.7 Apache FOP: XSL-FO

FOP sigue la tubería clásica del mundo XML:

1. el informe se escribe como XML (`ReportXml`, con los valores ya formateados);
2. una hoja XSLT (`report.xsl`) lo convierte en XSL-FO;
3. FOP pagina el XSL-FO y lo escribe en PDF.

XSL-FO nació para documentos paginados, y se nota: la cabecera de tabla se repite sin hacer nada, el índice usa `fo:page-number-citation`, «Page X of Y» usa `fo:page-number-citation-last` y la página apaisada es otro `simple-page-master`. La configuración activa la accesibilidad, PDF/A-2a y PDF/UA-1, y FOP **consigue los tres**:

```xml
    <accessibility>true</accessibility>
            <pdf-a-mode>PDF/A-2a</pdf-a-mode>
            <pdf-ua-mode>PDF/UA-1</pdf-ua-mode>
```

El `FopFactory` y la hoja XSLT compilada son caros y seguros para varios hilos, así que se crean una sola vez. Sus trampas:

- **Los metadatos fijados desde Java rompen los dos estándares.** `FOUserAgent.setTitle` y los métodos parecidos escriben en XMP texto plano donde XMP exige listas (`rdf:Alt`). Los metadatos van como XMP dentro de `fo:declarations`, y FOP los copia al diccionario de información.
- **El relleno de un bloque no desplaza su contenido** si el bloque no tiene también un margen. Hace falta `margin-left="0"`.
- **`fox:border-radius`, la extensión de FOP para esquinas redondeadas, no funciona en celdas de tabla.** La tarjeta es un bloque dentro de la celda.
- **Las fuentes viven dentro de un jar.** Un `ResourceResolver` propio sirve el esquema `classpath:` que usa `fop.xconf`.
- **Las filas sombreadas muestran líneas blancas muy finas entre celdas** al ampliar, porque FOP rellena cada celda por separado.
- **Una imagen sola en un bloque desborda su contenedor.** El bloque reserva bajo la imagen el descendente de la fuente, y un contenedor de la altura justa avisa «Content overflows the viewport». Con `font-size="0pt"` en el bloque la línea mide lo que la imagen. Los dibujos van en `fo:block-container` con posición absoluta (la banda, la guirnalda y el paisaje de la portada, el acebo de cada título) y con `role="artifact"`. FOP sigue avisando de que les falta texto alternativo, pero veraPDF los acepta como artefactos.

## 8. Primera ejecución

El script `samples` construye los motores que se le pidan, pasa sus pruebas de diseño y reúne los resultados. Para empezar, dos motores de familias opuestas:

```bash
jbang samples --engines openhtmltopdf,pdfbox
```

Al terminar imprime una tabla con páginas, tamaño, estándares y líneas de código de cada motor, y deja en `target/samples`:

- **`samples/`:** el PDF de cada motor;
- **`img/pages/`:** una imagen con todas las páginas de cada motor;
- **`img/compare-*.png`:** la misma página (portada, resumen, detalle y matriz) de cada motor, lado a lado.

Abre los dos PDF y compáralos: el diseño es el mismo, pero uno son 77 líneas de Java más una plantilla y el otro 900 líneas de dibujo.

## 9. Ejecución completa

```bash
mvn verify
jbang samples
jbang benchmark
```

1. **`mvn verify`** pasa las pruebas de todos los módulos: el contrato de diseño, el informe de 1.000 líneas, las instantáneas y veraPDF para los nueve motores.
2. **`jbang samples`** hace lo mismo y reúne los PDF y las imágenes. Con `--publish` actualiza las copias versionadas de `docs/`, que son las que muestra este tutorial.
3. **`jbang benchmark`** compila los benchmarks JMH de cada motor y los ejecuta en el classpath de su propio módulo. Los motores traen versiones incompatibles de las mismas bibliotecas (JasperReports 6 y 7, dos OpenPDF distintas), así que no pueden compartir JVM. Mide tres cosas:
   - **`warm`:** el tiempo y la memoria por documento con la JVM caliente y el generador reutilizado, como en un servidor;
   - **`coldStart`:** el primer documento de una JVM nueva, creación del generador incluida, como en una herramienta de línea de comandos o una función *serverless*;
   - **el tamaño del informe:** 100, 1.000 y 5.000 líneas.

Por defecto repite todo tres veces, cada vez en una JVM nueva, e imprime la mediana y cada ejecución. En el equipo del tutorial tardó una hora y tres cuartos. Antes de lanzarlo, una pasada corta comprueba en pocos minutos que todos los motores arrancan; sus cifras no sirven como medida:

```bash
jbang benchmark --quick
```

Tres scripts más completan los resultados:

- **`jbang benchmark --variants ...`** compara configuraciones alternativas de un motor (la sección 11 explica cuáles).
- **`jbang popularity`** cuenta las preguntas de cada librería en Stack Overflow por año; necesita conexión a Internet.
- **`jbang charts`** vuelve a dibujar los gráficos de `docs/img/charts/` a partir de las tablas de `docs/results/`.

Las opciones `--publish` de `benchmark`, `samples` y `popularity` sobrescriben esas tablas versionadas.

## 10. Resultados e interpretación

Los nueve motores pasan el contrato de diseño completo, con 100 y con 1.000 líneas. La misma página del resumen, generada por cada uno:

![La página del resumen ejecutivo generada por los nueve motores](docs/img/compare-summary.png)

Los nueve producen nueve páginas, y las diferencias que quedan son de detalle: el interlineado de cada motor, las esquinas cuadradas de DynamicReports o las líneas finas entre celdas de FOP. La misma comparación para la [portada](docs/img/compare-cover.png), el [detalle de facturas](docs/img/compare-detail.png) y la [matriz apaisada](docs/img/compare-matrix.png). La tabla siguiente enlaza el PDF de cada motor y una imagen con todas sus páginas.

### 10.1 Diseño, estándares y esfuerzo

| Motor | Páginas | KB | PDF/A | PDF/UA-1 | Etiquetado | Líneas de Java | Líneas de plantilla |
|---|---:|---:|---|---|---|---:|---:|
| [PDFBox](docs/samples/pdfbox.pdf) ([páginas](docs/img/pages/pdfbox.png)) | 9 | 407 | PDF/A-2U válido | No (fallan 9 reglas) | No | 900 | 0 |
| [OpenPDF](docs/samples/openpdf.pdf) ([páginas](docs/img/pages/openpdf.png)) | 9 | 414 | PDF/A-2U válido | No (fallan 9 reglas) | No | 716 | 0 |
| [iText](docs/samples/itext.pdf) ([páginas](docs/img/pages/itext.png)) | 9 | 514 | PDF/A-2A válido | **Válido** | Sí | 560 | 0 |
| [OpenHTMLtoPDF](docs/samples/openhtmltopdf.pdf) ([páginas](docs/img/pages/openhtmltopdf.png)) | 9 | 531 | PDF/A-2A válido | **Válido** | Sí | 77 | 501 |
| [Flying Saucer](docs/samples/flying-saucer.pdf) ([páginas](docs/img/pages/flying-saucer.png)) | 9 | 460 | No | No (fallan 10 reglas) | Sí | 49 | 501 |
| [Chromium](docs/samples/chromium.pdf) ([páginas](docs/img/pages/chromium.png)) | 9 | 457 | No | No (fallan 6 reglas) | Sí | 104 | 501 |
| [JasperReports](docs/samples/jasperreports.pdf) ([páginas](docs/img/pages/jasperreports.png)) | 9 | 429 | PDF/A-2U válido | No (fallan 8 reglas) | No | 225 | 922 |
| [DynamicReports](docs/samples/dynamicreports.pdf) ([páginas](docs/img/pages/dynamicreports.png)) | 9 | 570 | No | No (fallan 7 reglas) | Sí | 498 | 13 |
| [Apache FOP](docs/samples/fop.pdf) ([páginas](docs/img/pages/fop.png)) | 9 | 481 | PDF/A-2A válido | **Válido** | Sí | 262 | 609 |

![Líneas de Java y de plantilla que necesita cada motor para el mismo informe](docs/img/charts/effort.svg)

Las líneas no cuentan las vacías ni los comentarios. Las 501 líneas de plantilla de los tres motores HTML son la misma plantilla y la misma hoja de estilos, compartidas. El tamaño es casi todo imagen: los cinco dibujos navideños suman unos 200 KB en cada PDF, y el resto son las fuentes y el gráfico. Cómo leer la tabla:

- **Solo tres motores generan un PDF accesible y archivable a la vez** (PDF/UA-1 y PDF/A-2A): OpenHTMLtoPDF, iText y FOP. Los tres tienen algo en común: el documento lleva estructura (HTML, el modelo de *layout* de iText, XSL-FO) y el motor la convierte en etiquetas sin trabajo adicional.
- **Etiquetar no basta.** Flying Saucer, Chromium y DynamicReports etiquetan el documento, pero sus etiquetas no pasan PDF/UA-1. Un PDF «etiquetado» no es un PDF accesible hasta que lo confirma un validador.
- **El esfuerzo se mueve, no desaparece.** Los motores HTML necesitan muy poco Java, pero comparten 501 líneas de plantilla y CSS. JasperReports lleva el diseño a 922 líneas de JRXML. PDFBox y OpenPDF lo llevan todo a 900 y 716 líneas de Java. Los dibujos navideños lo muestran a pequeña escala: en la plantilla HTML son cinco reglas CSS; en PDFBox, iText y OpenPDF, coordenadas calculadas a mano; en JasperReports, un elemento de imagen en cada uno de los siete JRXML. La diferencia está en quién puede mantenerlo: una plantilla HTML la puede tocar cualquiera que sepa maquetar web; un `TableWriter` solo quien lo escribió.

### 10.2 Rendimiento

Medido con JMH en un equipo con Windows 11, un Intel Core de 11.ª generación con 8 hilos y Java 27 (Temurin 27+35). El proyecto compila para Java 25, y Java 27 es el JDK que tenía instalado el equipo al medir. Cada valor es la **mediana de tres ejecuciones**, cada una en una JVM nueva:

- **`warm`:** 3 iteraciones de calentamiento y 5 de medida, de 2 s cada una;
- **arranque en frío:** tres JVM por ejecución, con el informe de 100 líneas.

La memoria es la asignada por documento en el heap de Java (`gc.alloc.rate.norm`), es decir, la presión sobre el recolector, no el pico de memoria. En Chromium solo cuenta la parte Java: el navegador es otro proceso. Cada ejecución está en `docs/results/benchmarks.md`; los ficheros JSON de JMH quedan en `target/benchmarks` al ejecutar `jbang benchmark`.

Con el informe de referencia, de 100 líneas, las tres medidas ordenan los motores de forma distinta. PDFBox es el más rápido y el que menos memoria asigna; OpenPDF es el que antes da el primer documento; Chromium y JasperReports tardan más de 4 s en darlo:

![Tiempo, memoria y arranque en frío con el informe de 100 líneas](docs/img/charts/small-report.svg)

El gráfico siguiente muestra qué pasa al crecer el informe. Cada fila une los tiempos con 100, 1.000 y 5.000 líneas en escala logarítmica, donde la misma distancia significa el mismo factor. A la derecha, cuántas veces más tarda con 5.000 líneas que con 100: una línea corta es un motor que escala bien.

![Tiempo por documento con 100, 1.000 y 5.000 líneas, en escala logarítmica](docs/img/charts/scaling.svg)

Las cifras exactas:

| Motor | 100 líneas (ms) | 1.000 líneas (ms) | 5.000 líneas (ms) | Memoria por documento, 100 líneas (MB) | Arranque en frío (ms) |
|---|---:|---:|---:|---:|---:|
| PDFBox | 52 | 106 | 418 | 26 | 1.074 |
| OpenPDF | 348 | 370 | 631 | 199 | 715 |
| iText | 128 | 1.287 | 18.973 | 75 | 924 |
| OpenHTMLtoPDF | 168 | 704 | 2.862 | 81 | 1.874 |
| Flying Saucer | 505 | 822 | 2.725 | 241 | 2.188 |
| Chromium | 1.103 | 2.719 | 9.810 | 123 | 4.779 |
| JasperReports | 574 | 622 | 1.023 | 207 | 4.150 |
| DynamicReports | 864 | 954 | 1.471 | 262 | 2.476 |
| Apache FOP | 207 | 699 | 3.005 | 118 | 2.323 |

Qué se repite y qué no:

- **El orden se repite en las tres ejecuciones.** Con 100 líneas, PDFBox es el más rápido en las tres y Chromium el más lento. Entre medias, iText, OpenHTMLtoPDF y FOP van siempre por delante de los motores que escriben con OpenPDF.
- **Los valores absolutos no son del todo estables.** En la segunda ejecución, los tres últimos motores medidos (OpenHTMLtoPDF, OpenPDF y PDFBox) fueron entre un 20 y un 38 % más lentos que en las otras dos, todos a la vez: el equipo se ralentizó durante ese tramo. Fuera de él, solo Chromium con 1.000 líneas e iText con 5.000 varían más de un 15 %. La mediana deja fuera ese ruido, pero muestra por qué no hay que decidir por una sola ejecución.

Lo que dicen las cifras:

- **Los motores de informes escalan mejor.** Pasar de 100 a 5.000 líneas le cuesta 449 ms más a JasperReports, 607 ms a DynamicReports y 283 ms a OpenPDF. Están hechos para listados largos. A cambio, JasperReports tarda 4,2 s en arrancar en frío, en buena parte por compilar sus ocho plantillas. En un proceso que genera un único PDF y termina, ese arranque pesa más que todo lo demás.
- **El etiquetado de iText escala mal.** iText es rápido con 100 líneas, pero tarda 19 s con 5.000, 148 veces más. Un perfil con JFR atribuye más de la mitad del tiempo al etiquetado: `LayoutTaggingHelper.scanForNearestNextSiblingIndex` recorre los hermanos de cada celda de la tabla. La accesibilidad automática de iText se paga en informes con tablas muy largas.
- **Los motores HTML escalan de forma parecida a FOP.** OpenHTMLtoPDF, Flying Saucer y FOP añaden entre 2,2 y 2,8 s al pasar de 100 a 5.000 líneas: maquetar CSS o XSL-FO cuesta más por línea que rellenar bandas.
- **Chromium es el más lento con documentos pequeños** (1,1 s) y uno de los más lentos con grandes (9,8 s). Imprime dos veces por el índice, pasa el PDF por PDFBox y habla con un proceso externo. Es el precio del CSS completo.
- **PDFBox es el más rápido y el que menos memoria asigna,** pero solo después de desactivar GSUB. Con la configuración por defecto asigna 216 MB por documento en lugar de 30.
- **Los dibujos navideños pesan según cómo trate el motor las imágenes.** Los cuatro motores que escriben con OpenPDF o con su fork (OpenPDF, Flying Saucer, JasperReports y DynamicReports) son los más lentos con 100 líneas después de Chromium, y asignan entre 199 y 262 MB por documento. OpenPDF decodifica cada PNG a píxeles y los vuelve a comprimir al escribir cada documento. Los cinco dibujos son 13 MB de píxeles, y una prueba aislada mide 255 ms y 130 MB por documento solo por ellos. PDFBox, que copia los datos ya comprimidos del PNG, apenas los nota. Si generas muchos documentos pequeños con imágenes grandes, este coste puede pesar más que el motor.

### 10.3 Guía de decisión

![Qué motor elegir según lo que necesite tu sistema](docs/img/decision.svg)

| Si tu prioridad es... | Elige | Porque... |
|---|---|---|
| Maquetar con HTML y CSS y cumplir PDF/UA | OpenHTMLtoPDF | Pasa PDF/A-2A y PDF/UA-1 con 77 líneas de Java y una plantilla web |
| CSS moderno (flexbox, grid, SVG) | Chromium | Es el único con todo el CSS; asume de 1 a 10 s por documento y un navegador en el servidor |
| Listados largos agrupados y totalizados | JasperReports | Escala mejor (de 0,6 a 1,0 s entre 100 y 5.000 líneas) y tiene diseñador visual; sin PDF/UA en la edición libre |
| Accesibilidad sin HTML ni AGPL | Apache FOP | PDF/A-2A y PDF/UA-1, licencia Apache; exige aprender XSL-FO |
| API de documento en Java con PDF/UA | iText | Etiqueta solo; licencia AGPL o comercial, y cuidado con las tablas enormes |
| Máximo rendimiento y control total | PDFBox u OpenPDF | PDFBox: 52 ms con 100 líneas y 418 con 5.000. OpenPDF escala casi igual (631 ms), pero recodifica cada imagen. Todo el diseño es código Java tuyo |

## 11. Configuraciones avanzadas

Cada biblioteca tiene más opciones de las que usa el tutorial. Esta sección recoge, de la documentación oficial, las que cambian el tiempo, la memoria o el tamaño del fichero, y **mide una por motor**: la que más prometía para este informe. Cada variante es una configuración alternativa del generador (`Variant`). Antes de medirla, una prueba (`*VariantsTest`) comprueba que produce el mismo informe y que valida los estándares que dice cumplir. El benchmark compara las dos configuraciones en la misma ejecución:

```bash
jbang benchmark --engines itext --variants DEFAULT,UNTAGGED --lines 100,5000 --runs 1
```

### 11.1 Lo que cambia una sola opción

Una ejecución por motor, salvo Chromium, que se midió tres veces porque varía mucho de una medición a otra. Las cifras de cada fila se comparan entre sí: vienen de otra ejecución que la sección 10, así que sus valores absolutos no coinciden exactamente con los de allí. Todas están en `docs/results/variants.md`.

![Configuración del tutorial frente a una variante por motor: tiempo con 5.000 líneas, memoria y arranque en frío](docs/img/charts/variants.svg)

Cada celda va de la configuración del tutorial a la variante:

| Motor | Variante | Qué cambia | 100 líneas (ms) | 5.000 líneas (ms) | Memoria, 100 líneas (MB) | Arranque en frío (ms) | Qué se pierde |
|---|---|---|---:|---:|---:|---:|---|
| PDFBox | `GSUB` | La sustitución de glifos que PDFBox aplica por defecto | 51 → 196 | 390 → 5.008 | 26 → 219 | 728 → 1.012 | Nada: es la configuración de serie |
| OpenPDF | `FULL_COMPRESSION` | `writer.setFullCompression()` | 356 → 335 | 629 → 559 | 199 → 199 | 726 → 639 | Nada; el fichero baja de 414 a 408 KB |
| iText | `UNTAGGED` | Un `PdfDocument` sin `PdfADocument` ni `setTagged()` | 104 → 57 | 18.840 → 1.646 | 75 → 51 | 915 → 761 | PDF/A-2A y PDF/UA-1 |
| OpenHTMLtoPDF | `PDFA_2B` | Sin `usePdfUaAccessibility`, y PDF/A-2B en lugar de 2A | 167 → 115 | 3.034 → 1.318 | 82 → 67 | 2.000 → 1.895 | PDF/UA-1 y el nivel A de PDF/A |
| Flying Saucer | `FAST_COMPRESSION` | `renderer.setCompression(1)` | 522 → 513 | 2.807 → 1.541 | 241 → 241 | 2.123 → 1.915 | Un 4 % más de tamaño |
| Chromium | `LIGHT_FIRST_PASS` | La primera impresión, que solo cuenta páginas, sin etiquetas, marcadores ni fondos | 1.016 → 918 | 9.687 → 8.530 | 124 → 115 | 4.741 → 4.441 | Nada: el PDF final es el mismo |
| JasperReports | `PRECOMPILED` | Carga `.jasper` compilados durante la build | 568 → 566 | 1.005 → 1.035 | 207 → 207 | 4.120 → 1.571 | Nada; hay que recompilar al cambiar de versión |
| Apache FOP | `NO_COMPLEX_SCRIPTS` | `FopFactoryBuilder.setComplexScriptFeatures(false)` | 195 → 157 | 3.183 → 2.292 | 118 → 101 | 2.158 → 2.004 | El árabe y las escrituras índicas |

Lo que enseñan las mediciones:

- **La accesibilidad es lo que más cuesta.** iText sin etiquetas genera las 5.000 líneas 11 veces más rápido, y OpenHTMLtoPDF sin PDF/UA 2,3 veces más rápido y con un 19 % menos de memoria. Es el precio de construir el árbol de estructura. Si tu documento no tiene que ser accesible, ahorras mucho; si tiene que serlo, ese coste no se puede evitar.
- **Una opción de compresión puede valer casi el doble.** Flying Saucer comprime por defecto con el nivel máximo de Deflate (9). Con el nivel 1 tarda un 45 % menos con 5.000 líneas, y el fichero solo crece un 4 % (de 460 a 478 KB, medido por `FlyingSaucerVariantsTest`).
- **Precompilar elimina casi todo el arranque de JasperReports:** de 4,1 s a 1,6 s. Las plantillas se compilan durante la build con el plugin oficial de Maven, y el generador carga los `.jasper` con `JRLoader`:

```xml
                <groupId>net.sf.jasperreports</groupId>
                <artifactId>jasperreports-maven-plugin</artifactId>
                        <phase>process-classes</phase>
                            <goal>compile</goal>
```

  Los `.jasper` quedan atados a la versión de la biblioteca (la 7.0 rompió la compatibilidad con los anteriores), así que compilarlos en la build es más seguro que versionarlos.
- **La configuración por defecto de PDFBox es la peor.** Con GSUB activado, tarda 12,8 veces más con 5.000 líneas y asigna 8,4 veces más memoria.
- **FOP gana bastante sin escrituras complejas:** un 28 % menos de tiempo con 5.000 líneas y un 14 % menos de memoria, sin perder PDF/A-2A ni PDF/UA-1. Si tus documentos no tienen árabe ni escrituras índicas, es la opción de FOP que más rinde.
- **La compresión completa de OpenPDF apenas cambia nada.** Con 5.000 líneas tarda un 11 % menos, una diferencia del orden del ruido de una sola ejecución, y el fichero baja un 1,4 % (de 414 a 408 KB, medido por `OpenPdfVariantsTest`): casi todo el peso son las fuentes y las imágenes, que ya van comprimidas.
- **La primera pasada ligera de Chromium ayuda sobre todo con documentos grandes.** Con 5.000 líneas ahorra un 12 %, de 9,7 a 8,5 s en la mediana de tres ejecuciones, y gana en las tres. Con 100 líneas la mediana baja un 10 %, pero las ejecuciones de las dos configuraciones se solapan: Chromium varía mucho de una medición a otra.

### 11.2 Otras opciones, por biblioteca

Lo que la documentación ofrece y el tutorial no ha medido. La última columna dice si merece la pena probarlo con este informe.

| Biblioteca | Opción | Qué hace | ¿Para este informe? |
|---|---|---|---|
| PDFBox | `new PDDocument(IOUtils.createTempFileOnlyStreamCache())` | Guarda los búferes del documento en ficheros temporales en lugar del heap | No: 26 MB por documento no lo justifican; es para documentos enormes |
| PDFBox | Propiedad `org.apache.pdfbox.filter.deflatelevel` (de -1 a 9) | Nivel de compresión de los flujos | Sí, por lo que ha valido en Flying Saucer |
| PDFBox | `PDImageXObject.createFromByteArray` con PNG | Copia los datos comprimidos del PNG sin volver a codificarlos | Ya se usa; `LosslessFactory` recodifica y es más lento |
| OpenPDF | `writer.setCompressionLevel(0..9)` | Nivel de compresión de los flujos | Sí, es el mismo ajuste que ha valido en Flying Saucer |
| OpenPDF | `PdfPTable.setComplete(false)` y añadir la tabla por bloques | Escribe las filas ya completas y las libera | Solo con tablas mucho más largas: 5.000 filas tardan 631 ms |
| OpenPDF | Dibujos en JPEG en lugar de PNG | Un JPEG se incrusta tal cual (`DCTDecode`), sin decodificarlo ni volver a comprimirlo | Probablemente sí: los dibujos le cuestan 255 ms por documento. A cambio, el JPEG deja artefactos en los colores planos; sin medir |
| iText | `new Table(widths, true)` con `flush()` y `complete()` | Tabla grande: escribe las filas según se añaden | Quizá contra el coste del etiquetado; sin probar junto al índice, que se mueve a su sitio al final |
| iText | `immediateFlush = true` | Escribe cada página al llenarla | Exige otra estrategia para el índice (dos pasadas) |
| iText | `WriterProperties.useSmartMode()` | Reutiliza recursos idénticos | No: sirve sobre todo al unir PDF |
| iText | WTPDF (`WellTaggedPdfConformance`, desde 9.6) | Etiquetado según Well-Tagged PDF, alineado con PDF/UA-2 | Para documentos que deban cumplir PDF/UA-2 |
| OpenHTMLtoPDF | `useCacheStore(CacheStore.PDF_FONT_METRICS, ...)` | Comparte las métricas de las fuentes entre documentos | Poco: las fuentes ya se procesan una vez |
| OpenHTMLtoPDF | `useFastMode()` | Obsoleto, no hace nada: el renderizador rápido es el único | Retirado del código |
| Flying Saucer | Reutilizar un `ITextRenderer` | `setDocument` reinicia su estado | Ganancia pequeña |
| Flying Saucer | Módulo `flying-saucer-chrome-pdf` | Imprime con chrome-headless-shell desde Flying Saucer | Es la opción de Chromium, con su coste |
| Chromium | `setContent` con `WaitUntilState.DOMCONTENTLOADED` | No espera al evento `load` | Poco: el generador ya espera a las fuentes |
| Chromium | Paged.js | Polyfill de Paged Media en el navegador, con `target-counter` | Una impresión en lugar de dos, pero pagina en JavaScript y otros informan de que es lento en documentos largos |
| Chromium | Gotenberg | Servicio Docker con Chromium y una API HTTP | Saca el navegador de la JVM; cambia la arquitectura, no el coste |
| JasperReports | Virtualizadores (`JRSwapFileVirtualizer`, `JRFileVirtualizer`, `JRGzipVirtualizer`) | Mueven páginas ya rellenadas a disco o las comprimen | Solo con informes enormes; cuestan tiempo |
| JasperReports | Propiedad net.sf.jasperreports.compiler.java | Elige el compilador de expresiones (JDT o el del JDK) | Irrelevante si se precompila |
| DynamicReports | Reutilizar el `JasperReportBuilder` y cambiar solo parámetros | El builder guarda el diseño y el informe compilado; el generador del tutorial crea builders nuevos en cada documento | Probablemente sí: compila en cada documento. Exige pasar los números de página como parámetros |
| DynamicReports | `setVirtualizer(...)` | El virtualizador de JasperReports | Igual que en JasperReports |
| FOP | `FOUserAgent.setConserveMemoryPolicy(true)` | Serializa el árbol de áreas a disco | Memoria a cambio de tiempo; hay fallos conocidos combinado con la accesibilidad |
| FOP | Varias `fo:page-sequence` | Libera memoria al terminar cada secuencia | Poco: «Page X of Y» es una referencia hacia delante y retiene páginas igualmente |
| FOP | `<use-object-streams>true</use-object-streams>` (desde 2.11) | Flujos de objetos | Fichero más pequeño; hay que validar PDF/A |
| FOP | Saxon-HE como procesador XSLT | Otro procesador en lugar del XSLTC del JDK | Sin medir; la hoja ya se compila una vez |

En las notas de versión recientes hay tres novedades de rendimiento:

- **FOP 2.12** reduce la memoria de los documentos grandes y etiquetados.
- **JasperReports 7.0.6** añadió el plugin de Maven que usa la variante precompilada.
- **iText 9.1** aceleró el etiquetado de tablas grandes: su propio ejemplo, una tabla etiquetada de 50.000 celdas, pasa de 300 s a 7,5 s. La versión del tutorial ya lo incluye, y aun así la tabla de 5.000 filas tarda 19 s etiquetada, así que algo de este informe no aprovecha esa mejora.

Las de PDFBox y OpenPDF no anuncian cambios de rendimiento.

## 12. Entornos visuales

Ninguna de estas bibliotecas obliga a usar una herramienta gráfica, pero varias la tienen, para diseñar la plantilla o para inspeccionar el PDF resultante. Para el diseño, la pregunta importante es si una persona sin conocimientos de Java puede cambiar el documento.

| Tecnología | Herramienta | Para qué | Licencia y estado |
|---|---|---|---|
| JasperReports | **Jaspersoft Studio** | Diseñador visual de JRXML basado en Eclipse: bandas arrastrando elementos, vista previa con datos, compilación | Edición Community gratuita y edición Professional de pago. La versión más reciente que se encuentra publicada (7.0.6) va por detrás de la biblioteca 7.1.1: conviene comprobar que sus JRXML cargan en tu versión |
| DynamicReports | Ninguna | El informe se escribe en Java; su web remite al antiguo iReport, retirado | — |
| Motores HTML | **El navegador** | La plantilla se abre en cualquier navegador. En las DevTools de Chrome, *Rendering → Emulate CSS media type: print* aplica las reglas de impresión | Gratis. Es exacto para Chromium y aproximado para OpenHTMLtoPDF y Flying Saucer, que no entienden todo el CSS del navegador |
| OpenHTMLtoPDF | **Sandbox en línea** (sandbox.openhtmltopdf.com) | Pegar HTML y ver el PDF al momento | Gratis, pero ejecuta la versión 1.0.10, de 2021 |
| Flying Saucer | `XHTMLPanel` | Un visor Swing del XHTML maquetado | Incluido en la biblioteca; sin herramienta de diseño |
| iText | **RUPS** | Inspector de la estructura interna del PDF: objetos, flujos, etiquetas | AGPL. El diseñador de plantillas **iText DITO** dejó de mantenerse en noviembre de 2023; su sucesor comercial es Apryse Fluent |
| PDFBox | **PDFDebugger** (`pdfbox-app debug`) | Inspector de objetos, fuentes y flujos de un PDF cualquiera | Apache 2.0, activo |
| Apache FOP | **Altova StyleVision**, **Oxygen XML** | Diseñadores e IDE que generan o editan XSLT y XSL-FO | Comerciales: StyleVision Professional cuesta unos 350 USD según un distribuidor, y Oxygen se vende por suscripción. No hay un diseñador visual libre de XSL-FO |
| Todos | **veraPDF** | Validador de PDF/A y PDF/UA con interfaz gráfica, el mismo que usan las pruebas de este tutorial | Libre (GPL y MPL) |

Para quien no programa, la frontera está clara. JasperReports tiene un diseñador real. Los motores HTML permiten maquetar con las herramientas web de siempre y ver el resultado en un navegador. Con el resto, cada cambio de diseño pasa por un desarrollador.

## 13. Cuánto se usa cada librería

Maven Central no publica el histórico de descargas: Sonatype solo enseña las estadísticas a quien publica cada artefacto. La serie pública más larga es la de **preguntas en Stack Overflow**, que el script `popularity` cuenta por año con la API de Stack Exchange:

```bash
jbang popularity
```

Sin clave, la API admite unas 300 peticiones al día por IP, y una ejecución completa hace unas 140. Las respuestas se guardan en `target/stackexchange-cache.json`, así que repetir el script no consume cuota (`--refresh` vuelve a preguntar). Con una clave gratuita de Stack Apps (`--key`) el límite sube a 10.000 al día.

Stack Overflow ha perdido la mayor parte de su actividad: de 2,18 millones de preguntas en 2016 a 109.000 en 2025. Con cifras absolutas todas las curvas caen, así que el gráfico divide las preguntas de cada librería entre las de todo el sitio, por cada 100.000. Así queda el **peso relativo** de cada librería dentro de lo que se sigue preguntando:

![Preguntas de cada librería en Stack Overflow por cada 100.000 preguntas del sitio, 2016-2025](docs/img/charts/popularity.svg)

| Librería | 2016 | 2025 | Tendencia |
|---|---:|---:|---|
| iText | 70,2 | 79,8 | La más preguntada los diez años: baja hasta 36,5 en 2022 y vuelve a subir |
| PDFBox | 17,5 | 52,3 | Triplica su peso: la alternativa libre más consultada |
| JasperReports | 47,0 | 25,7 | Pierde peso cada año hasta 2023 (8,1) y repunta en 2024 y 2025 |
| Apache FOP | 7,0 | 1,8 | Minoritaria: entre 3 y 7 casi toda la década, y 1,8 en 2025 |
| Chromium (Puppeteer o Playwright con «pdf») | 0 | 3,7 | Aparece en 2017 y crece |
| OpenPDF | 0 | 3,7 | Crece desde 2018, con pocas preguntas en cifras absolutas |
| Flying Saucer | 1,2 | 0,9 | Estable y residual |
| OpenHTMLtoPDF | 0 | 0,5 en 2024; ninguna en 2025 | Pequeña y estable |
| DynamicReports | 2,1 | 0,4 en 2023; ninguna después | Desaparece, coherente con un proyecto sin versiones desde 2023 |

Cómo leer estos datos con cautela:

- **Una pregunta no es un uso.** Las librerías maduras y bien documentadas generan menos preguntas por usuario, y las difíciles generan más. La serie mide interés y fricción a la vez.
- **Desde 2023 casi todas suben a la vez.** Probablemente, mientras el sitio se vacía, las preguntas que quedan son más técnicas y de nicho, como estas. Compara las librerías entre sí dentro del mismo año, más que un año con otro.
- **Las etiquetas no son exactas.** Es probable que muchas preguntas sobre OpenPDF u OpenHTMLtoPDF usen las etiquetas `itext` o `flying-saucer`, de las que derivan. La etiqueta `itext` incluye también la versión para .NET, y la serie de Chromium cuenta preguntas de cualquier lenguaje.
- **Con pocas preguntas, una sola mueve mucho la cifra.** En 2025 una pregunta vale 0,9 puntos, así que las librerías pequeñas oscilan mucho.

Aun así, la serie confirma dos movimientos que coinciden con el resto del tutorial: PDFBox e iText concentran cada vez más la atención, y las herramientas de informes clásicas (JasperReports, DynamicReports, FOP) la pierden.

## 14. Conclusiones

1. **El mismo informe se puede generar con nueve tecnologías, pero el código necesario va de 49 a 900 líneas de Java.** La diferencia la absorbe quién maqueta: tu código (PDFBox, 900 líneas), una plantilla (los motores HTML, 501 líneas compartidas) o un formato propio (JRXML, 922 líneas; XSLT y configuración de FOP, 609 líneas).
2. **HTML y CSS son una forma realista de maquetar PDF sin aprender una API de dibujo,** con dos condiciones. La primera es escribir CSS 2.1 más Paged Media, sin flexbox ni grid. La segunda es conocer las extensiones y limitaciones del motor: `-fs-table-paginate`, el ancho de la primera página, las cajas de margen declaradas una vez. Con eso OpenHTMLtoPDF produce el PDF más completo del tutorial, PDF/A-2A y PDF/UA-1 válidos, en 168 ms.
3. **Solo tres de nueve motores producen un PDF que valida como accesible:** OpenHTMLtoPDF, iText y FOP. Con la Ley Europea de Accesibilidad en vigor, este criterio puede descartar opciones antes que el rendimiento. Tres motores más etiquetan sin llegar a validar.
4. **Una sola opción de configuración pesa tanto como elegir otra biblioteca.**
   - PDFBox con su configuración de serie (GSUB activado) tarda 13 veces más con 5.000 líneas y asigna 8 veces más memoria.
   - iText sin etiquetas genera las 5.000 líneas 11 veces más rápido.
   - Flying Saucer con compresión de nivel 1 tarda un 45 % menos.
   - JasperReports con plantillas precompiladas arranca 2,6 veces antes.

   Mide antes de elegir y mide después de configurar.
5. **Para listados largos, los motores de informes escalan mejor:** JasperReports pasa de 574 ms a 1,0 s entre 100 y 5.000 líneas, mientras iText, con etiquetado, pasa de 128 ms a 19 s.
6. **Gratis no siempre significa sin condiciones.** iText es AGPL: o publicas tu aplicación con la misma licencia o pagas. JasperReports reserva el etiquetado a sus extensiones de pago. DynamicReports no publica versiones desde 2023 y ata el proyecto a JasperReports 6.
7. **Solo JasperReports y los motores HTML permiten cambiar el diseño sin programar Java:** el primero con Jaspersoft Studio, los segundos con cualquier editor web y la vista de impresión del navegador. En el resto, cada cambio de diseño pasa por un desarrollador.
8. **El interés se concentra en PDFBox e iText.** En Stack Overflow, normalizado por la caída general del sitio, PDFBox triplica su peso entre 2016 y 2025 (de 17,5 a 52,3 preguntas por cada 100.000) e iText sigue siendo la más preguntada (79,8). DynamicReports no tiene ninguna pregunta desde 2024.
9. **Las imágenes también se miden.** Los cinco dibujos navideños son el mismo PNG para todos, pero OpenPDF, y con él Flying Saucer, JasperReports y DynamicReports, los decodifica y los vuelve a comprimir en cada documento: unos 255 ms y 130 MB más por documento. PDFBox copia los datos ya comprimidos y apenas los nota. Un diseño más vistoso puede cambiar el orden de los motores.

