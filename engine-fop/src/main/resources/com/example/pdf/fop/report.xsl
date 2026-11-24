<?xml version="1.0" encoding="UTF-8"?>
<!--
  Turns the report XML written by ReportXml into XSL-FO. It reproduces the shared design (report.css): the same
  colours, sizes, margins and column shares.

  One XSL-FO rule matters everywhere below: padding and borders on a block do not move its content unless a margin
  is also set. With only padding, the content keeps the parent's indent and the padding and background hang out to
  the left. That is why boxed blocks declare margin-left="0" and margin-right="0".
-->
<xsl:stylesheet version="1.0"
                xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
                xmlns:fo="http://www.w3.org/1999/XSL/Format"
                xmlns:fox="http://xmlgraphics.apache.org/fop/extensions">

    <xsl:output method="xml" encoding="UTF-8"/>

    <xsl:variable name="pine" select="'#123B2A'"/>
    <xsl:variable name="crimson" select="'#C62828'"/>
    <xsl:variable name="grey-text" select="'#5F6B63'"/>
    <xsl:variable name="grey-line" select="'#8F9A92'"/>
    <xsl:variable name="rule" select="'#DCE3DD'"/>
    <xsl:variable name="shade" select="'#F3F6F1'"/>
    <xsl:variable name="group" select="'#E1EADF'"/>
    <xsl:variable name="pink" select="'#FBECEC'"/>
    <xsl:variable name="pink-shade" select="'#F4D9D9'"/>
    <xsl:variable name="gold" select="'#D4A017'"/>
    <xsl:variable name="t" select="/report/texts"/>

    <!-- ============================================================== shared styles -->

    <xsl:attribute-set name="heading">
        <xsl:attribute name="role">H2</xsl:attribute>
        <xsl:attribute name="font-size">17pt</xsl:attribute>
        <xsl:attribute name="font-weight">bold</xsl:attribute>
        <xsl:attribute name="padding-after">2mm</xsl:attribute>
        <xsl:attribute name="border-after-style">solid</xsl:attribute>
        <xsl:attribute name="border-after-width">0.8pt</xsl:attribute>
        <xsl:attribute name="border-after-color">#C62828</xsl:attribute>
        <xsl:attribute name="space-after">4mm</xsl:attribute>
        <xsl:attribute name="keep-with-next.within-page">always</xsl:attribute>
    </xsl:attribute-set>

    <xsl:attribute-set name="paragraph">
        <xsl:attribute name="space-after">3mm</xsl:attribute>
        <xsl:attribute name="text-align">justify</xsl:attribute>
    </xsl:attribute-set>

    <xsl:attribute-set name="data-table">
        <xsl:attribute name="table-layout">fixed</xsl:attribute>
        <xsl:attribute name="width">100%</xsl:attribute>
        <xsl:attribute name="border-collapse">collapse</xsl:attribute>
        <xsl:attribute name="font-size">8pt</xsl:attribute>
        <xsl:attribute name="line-height">1.3</xsl:attribute>
    </xsl:attribute-set>

    <xsl:attribute-set name="header-cell">
        <xsl:attribute name="background-color">#123B2A</xsl:attribute>
        <xsl:attribute name="color">#FFFFFF</xsl:attribute>
        <xsl:attribute name="font-weight">bold</xsl:attribute>
        <xsl:attribute name="padding-top">1.6mm</xsl:attribute>
        <xsl:attribute name="padding-bottom">1.6mm</xsl:attribute>
    </xsl:attribute-set>

    <xsl:attribute-set name="body-cell">
        <xsl:attribute name="padding-top">1.1mm</xsl:attribute>
        <xsl:attribute name="padding-bottom">1.1mm</xsl:attribute>
        <xsl:attribute name="border-after-style">solid</xsl:attribute>
        <xsl:attribute name="border-after-width">0.3pt</xsl:attribute>
        <xsl:attribute name="border-after-color">#DCE3DD</xsl:attribute>
    </xsl:attribute-set>

    <xsl:attribute-set name="grand-row">
        <xsl:attribute name="background-color">#C62828</xsl:attribute>
        <xsl:attribute name="color">#FFFFFF</xsl:attribute>
        <xsl:attribute name="font-weight">bold</xsl:attribute>
        <xsl:attribute name="keep-together.within-page">always</xsl:attribute>
    </xsl:attribute-set>

    <xsl:attribute-set name="margin-text">
        <xsl:attribute name="font-size">7.5pt</xsl:attribute>
        <xsl:attribute name="color">#5F6B63</xsl:attribute>
        <xsl:attribute name="text-align-last">justify</xsl:attribute>
    </xsl:attribute-set>

    <!-- ============================================================== document -->

    <xsl:template match="/report">
        <fo:root xml:lang="{@lang}" font-family="Noto Sans" font-size="9.5pt" line-height="1.45" color="{$pine}">
            <fo:layout-master-set>
                <fo:simple-page-master master-name="cover" page-width="210mm" page-height="297mm">
                    <fo:region-body/>
                </fo:simple-page-master>
                <fo:simple-page-master master-name="portrait" page-width="210mm" page-height="297mm"
                                       margin-left="18mm" margin-right="18mm">
                    <fo:region-body margin-top="22mm" margin-bottom="20mm"/>
                    <fo:region-before extent="22mm" display-align="after"/>
                    <fo:region-after extent="20mm" display-align="before"/>
                </fo:simple-page-master>
                <fo:simple-page-master master-name="landscape" page-width="297mm" page-height="210mm"
                                       margin-left="18mm" margin-right="18mm">
                    <fo:region-body margin-top="22mm" margin-bottom="20mm"/>
                    <fo:region-before extent="22mm" display-align="after"/>
                    <fo:region-after extent="20mm" display-align="before"/>
                </fo:simple-page-master>
            </fo:layout-master-set>

            <!--
              Document metadata as XMP. FOP copies it to the document information dictionary. Set through the
              user agent instead, FOP writes dc:title, dc:description and dc:subject as plain text, while XMP
              requires a language alternative or a bag: PDF/A rejects the schema and PDF/UA finds no title.
            -->
            <fo:declarations>
                <x:xmpmeta xmlns:x="adobe:ns:meta/">
                    <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
                        <rdf:Description rdf:about="" xmlns:dc="http://purl.org/dc/elements/1.1/">
                            <dc:title>
                                <rdf:Alt>
                                    <rdf:li xml:lang="x-default"><xsl:value-of select="metadata/@title"/></rdf:li>
                                </rdf:Alt>
                            </dc:title>
                            <dc:creator>
                                <rdf:Seq>
                                    <rdf:li><xsl:value-of select="metadata/@author"/></rdf:li>
                                </rdf:Seq>
                            </dc:creator>
                            <dc:description>
                                <rdf:Alt>
                                    <rdf:li xml:lang="x-default"><xsl:value-of select="metadata/@subject"/></rdf:li>
                                </rdf:Alt>
                            </dc:description>
                        </rdf:Description>
                        <rdf:Description rdf:about="" xmlns:pdf="http://ns.adobe.com/pdf/1.3/">
                            <pdf:Keywords><xsl:value-of select="metadata/@keywords"/></pdf:Keywords>
                        </rdf:Description>
                    </rdf:RDF>
                </x:xmpmeta>
            </fo:declarations>

            <fo:bookmark-tree>
                <xsl:for-each select="sections/section">
                    <fo:bookmark internal-destination="{@id}">
                        <fo:bookmark-title><xsl:value-of select="."/></fo:bookmark-title>
                    </fo:bookmark>
                </xsl:for-each>
            </fo:bookmark-tree>

            <xsl:call-template name="cover"/>

            <fo:page-sequence master-reference="portrait">
                <xsl:call-template name="page-margins"/>
                <fo:flow flow-name="xsl-region-body">
                    <xsl:call-template name="contents"/>
                    <xsl:apply-templates select="summary"/>
                    <xsl:apply-templates select="regions"/>
                    <xsl:apply-templates select="detail"/>
                </fo:flow>
            </fo:page-sequence>

            <fo:page-sequence master-reference="landscape">
                <xsl:call-template name="page-margins"/>
                <fo:flow flow-name="xsl-region-body">
                    <xsl:apply-templates select="matrix"/>
                </fo:flow>
            </fo:page-sequence>

            <!-- Its last page is the last page of the document: the footer cites it as the total -->
            <fo:page-sequence master-reference="portrait" id="last-sequence">
                <xsl:call-template name="page-margins"/>
                <fo:flow flow-name="xsl-region-body">
                    <xsl:apply-templates select="notes"/>
                </fo:flow>
            </fo:page-sequence>
        </fo:root>
    </xsl:template>

    <!-- Header and footer of every page but the cover, which uses a page master without these regions -->
    <xsl:template name="page-margins">
        <fo:static-content flow-name="xsl-region-before">
            <fo:block xsl:use-attribute-sets="margin-text" padding-after="4mm">
                <xsl:value-of select="$t/@header"/>
                <fo:leader leader-pattern="space"/>
                <xsl:value-of select="/report/@quarter"/>
            </fo:block>
        </fo:static-content>
        <fo:static-content flow-name="xsl-region-after">
            <fo:block xsl:use-attribute-sets="margin-text" padding-before="4mm">
                <xsl:value-of select="$t/@confidential"/>
                <fo:leader leader-pattern="space"/>
                <fo:inline color="{$pine}">
                    <xsl:value-of select="$t/@pagePrefix"/>
                    <fo:page-number/>
                    <xsl:value-of select="$t/@pageSeparator"/>
                    <fo:page-number-citation-last ref-id="last-sequence"/>
                </fo:inline>
            </fo:block>
        </fo:static-content>
    </xsl:template>

    <xsl:template name="heading">
        <xsl:param name="id"/>
        <xsl:call-template name="holly-heading">
            <xsl:with-param name="id" select="$id"/>
            <xsl:with-param name="text" select="/report/sections/section[@id = $id]"/>
        </xsl:call-template>
    </xsl:template>

    <!--
      A heading with the holly standing on its rule. The wrapper container is the reference area of the absolutely
      positioned holly (an artifact): 14 x 7 mm, right edge on the text area, bottom edge on the rule. The heading is
      17 pt x 1.45 line height + 2 mm padding + 0.8 pt rule = about 10.98 mm tall, so the holly starts at 3.98 mm.
    -->
    <xsl:template name="holly-heading">
        <xsl:param name="id"/>
        <xsl:param name="text"/>
        <xsl:param name="space-after" select="'4mm'"/>
        <fo:block-container keep-with-next.within-page="always" space-after="{$space-after}">
            <fo:block-container absolute-position="absolute" top="3.98mm" right="0mm" width="14mm" height="7mm">
                <fo:block font-size="0pt" line-height="1">
                    <fo:external-graphic src="url('{/report/images/@holly}')" content-width="14mm" content-height="7mm"
                                         role="artifact"/>
                </fo:block>
            </fo:block-container>
            <fo:block xsl:use-attribute-sets="heading" id="{$id}" space-after="0mm">
                <xsl:value-of select="$text"/>
            </fo:block>
        </fo:block-container>
    </xsl:template>

    <!-- ============================================================== cover and contents -->

    <xsl:template name="cover">
        <fo:page-sequence master-reference="cover">
            <fo:flow flow-name="xsl-region-body">
                <fo:block-container absolute-position="absolute" top="0mm" left="0mm" width="210mm" height="135mm">
                    <fo:block font-size="0pt" line-height="1">
                        <fo:external-graphic src="url('{images/@band}')" content-width="210mm" content-height="135mm"
                                             role="artifact"/>
                    </fo:block>
                </fo:block-container>
                <fo:block-container absolute-position="absolute" top="135mm" left="0mm" width="210mm" height="28mm">
                    <fo:block font-size="0pt" line-height="1">
                        <fo:external-graphic src="url('{images/@garland}')" content-width="210mm" content-height="28mm"
                                             role="artifact"/>
                    </fo:block>
                </fo:block-container>
                <fo:block-container absolute-position="absolute" top="247mm" left="0mm" width="210mm" height="50mm">
                    <fo:block font-size="0pt" line-height="1">
                        <fo:external-graphic src="url('{images/@scene}')" content-width="210mm" content-height="50mm"
                                             role="artifact"/>
                    </fo:block>
                </fo:block-container>
                <fo:block-container height="105mm" padding-top="30mm">
                    <fo:block margin-left="20mm">
                        <fo:external-graphic src="url('{images/@logo}')" content-width="30mm" content-height="30mm"
                                             fox:alt-text="{$t/@logoAlt}"/>
                    </fo:block>
                    <fo:block margin-left="20mm" space-before="8mm" color="#FFFFFF" font-size="13pt"
                              font-weight="bold">
                        <xsl:value-of select="$t/@company"/>
                    </fo:block>
                </fo:block-container>
                <fo:block margin-left="20mm" margin-right="20mm" space-before="34mm">
                    <fo:block role="H1" font-size="34pt" font-weight="bold" line-height="1.15" space-after="4mm">
                        <xsl:value-of select="$t/@title"/>
                    </fo:block>
                    <fo:block font-size="15pt" color="{$crimson}" space-after="10mm">
                        <xsl:value-of select="concat(@quarter, ' &#183; ', $t/@subtitle)"/>
                    </fo:block>
                    <fo:block-container width="40mm" height="1.5mm" background-color="{$gold}" space-after="8mm">
                        <fo:block/>
                    </fo:block-container>
                    <fo:block font-size="10pt" color="{$grey-text}" space-after="1.5mm">
                        <xsl:value-of select="$t/@preparedBy"/>
                    </fo:block>
                    <fo:block font-size="10pt" color="{$grey-text}">
                        <xsl:value-of select="$t/@confidential"/>
                    </fo:block>
                    <fo:block font-size="16pt" font-weight="bold" line-height="1.45" color="{$crimson}" space-before="8mm">
                        <xsl:value-of select="$t/@greeting"/>
                    </fo:block>
                </fo:block>
            </fo:flow>
        </fo:page-sequence>
    </xsl:template>

    <!-- Page numbers come from fo:page-number-citation: FOP resolves them after the layout, in one pass -->
    <xsl:template name="contents">
        <xsl:call-template name="holly-heading">
            <xsl:with-param name="id" select="'contents'"/>
            <xsl:with-param name="text" select="$t/@contents"/>
            <xsl:with-param name="space-after" select="'6mm'"/>
        </xsl:call-template>
        <xsl:for-each select="sections/section">
            <fo:block font-size="11pt" padding-before="2.5mm" padding-after="2.5mm" border-after-style="dotted"
                      border-after-width="0.5pt" border-after-color="{$grey-line}" text-align-last="justify">
                <fo:basic-link internal-destination="{@id}" fox:alt-text="{.}">
                    <xsl:value-of select="."/>
                </fo:basic-link>
                <fo:leader leader-pattern="space"/>
                <fo:inline font-weight="bold" color="{$crimson}">
                    <fo:page-number-citation ref-id="{@id}"/>
                </fo:inline>
            </fo:block>
        </xsl:for-each>
    </xsl:template>

    <!-- ============================================================== summary -->

    <xsl:template match="summary">
        <fo:block break-before="page">
            <xsl:call-template name="heading">
                <xsl:with-param name="id" select="'summary'"/>
            </xsl:call-template>
            <xsl:for-each select="p">
                <fo:block xsl:use-attribute-sets="paragraph"><xsl:value-of select="."/></fo:block>
            </xsl:for-each>

            <!-- Four cards separated by empty 2.5 mm columns, the border-spacing of the stylesheet -->
            <fo:table table-layout="fixed" width="100%" space-before="3mm" space-after="5mm">
                <xsl:for-each select="kpi">
                    <xsl:if test="position() &gt; 1">
                        <fo:table-column column-width="2.5mm"/>
                    </xsl:if>
                    <fo:table-column column-width="proportional-column-width(1)"/>
                </xsl:for-each>
                <fo:table-body>
                    <fo:table-row>
                        <xsl:for-each select="kpi">
                            <xsl:if test="position() &gt; 1">
                                <fo:table-cell><fo:block/></fo:table-cell>
                            </xsl:if>
                            <!-- fox:border-radius rounds blocks but not table cells: the card is a block inside -->
                            <fo:table-cell>
                                <fo:block margin-left="0" margin-right="0" background-color="{$shade}"
                                          border-before-style="solid" border-before-width="1.2mm"
                                          border-before-color="{$crimson}" fox:border-radius="2.5mm"
                                          padding="3.5mm 4mm">
                                    <fo:block font-size="8pt" color="{$grey-text}"><xsl:value-of select="@label"/></fo:block>
                                    <fo:block font-size="13pt" font-weight="bold"><xsl:value-of select="@value"/></fo:block>
                                    <fo:block font-size="8.5pt" font-weight="bold">
                                        <xsl:attribute name="color">
                                            <xsl:choose>
                                                <xsl:when test="@positive = 'true'">#1B7F4C</xsl:when>
                                                <xsl:otherwise>#B3261E</xsl:otherwise>
                                            </xsl:choose>
                                        </xsl:attribute>
                                        <xsl:value-of select="@change"/>
                                    </fo:block>
                                </fo:block>
                            </fo:table-cell>
                        </xsl:for-each>
                    </fo:table-row>
                </fo:table-body>
            </fo:table>

            <fo:block margin-left="0" margin-right="0" background-color="{$pink}" border-start-style="solid"
                      border-start-width="1.5mm" border-start-color="{$crimson}" fox:border-radius="2mm"
                      padding="4mm 5mm 1mm 5mm">
                <fo:block font-weight="bold" color="{$crimson}" space-after="1mm">
                    <xsl:value-of select="$t/@insightTitle"/>
                </fo:block>
                <fo:block xsl:use-attribute-sets="paragraph"><xsl:value-of select="insight"/></fo:block>
            </fo:block>
        </fo:block>
    </xsl:template>

    <!-- ============================================================== regions -->

    <xsl:template match="regions">
        <fo:block break-before="page">
            <xsl:call-template name="heading">
                <xsl:with-param name="id" select="'regions'"/>
            </xsl:call-template>
            <fo:block xsl:use-attribute-sets="paragraph"><xsl:value-of select="$t/@regionsIntro"/></fo:block>
            <fo:block space-before="4mm" line-height="1">
                <fo:external-graphic src="url('{/report/images/@chart}')" content-width="174mm"
                                     fox:alt-text="{$t/@chartAlt}"/>
            </fo:block>
            <fo:block font-size="8pt" font-style="italic" color="{$grey-text}" text-align="center" space-after="9mm">
                <xsl:value-of select="$t/@chartCaption"/>
            </fo:block>

            <fo:table xsl:use-attribute-sets="data-table">
                <fo:table-column column-width="proportional-column-width(28)"/>
                <fo:table-column column-width="proportional-column-width(16)"/>
                <fo:table-column column-width="proportional-column-width(16)"/>
                <fo:table-column column-width="proportional-column-width(22)"/>
                <fo:table-column column-width="proportional-column-width(18)"/>
                <xsl:call-template name="table-header">
                    <xsl:with-param name="numeric-from" select="2"/>
                    <xsl:with-param name="padding" select="'2mm'"/>
                </xsl:call-template>
                <fo:table-body>
                    <xsl:for-each select="row">
                        <fo:table-row keep-together.within-page="always">
                            <xsl:call-template name="shade"/>
                            <xsl:call-template name="cell"><xsl:with-param name="text" select="@region"/></xsl:call-template>
                            <xsl:call-template name="number"><xsl:with-param name="text" select="@invoices"/></xsl:call-template>
                            <xsl:call-template name="number"><xsl:with-param name="text" select="@units"/></xsl:call-template>
                            <xsl:call-template name="number"><xsl:with-param name="text" select="@revenue"/></xsl:call-template>
                            <xsl:call-template name="number"><xsl:with-param name="text" select="@share"/></xsl:call-template>
                        </fo:table-row>
                    </xsl:for-each>
                    <fo:table-row xsl:use-attribute-sets="grand-row">
                        <xsl:call-template name="cell"><xsl:with-param name="text" select="$t/@grandTotal"/></xsl:call-template>
                        <xsl:call-template name="number"><xsl:with-param name="text" select="total/@invoices"/></xsl:call-template>
                        <xsl:call-template name="number"><xsl:with-param name="text" select="total/@units"/></xsl:call-template>
                        <xsl:call-template name="number"><xsl:with-param name="text" select="total/@revenue"/></xsl:call-template>
                        <xsl:call-template name="number"><xsl:with-param name="text" select="total/@share"/></xsl:call-template>
                    </fo:table-row>
                </fo:table-body>
            </fo:table>
        </fo:block>
    </xsl:template>

    <!-- ============================================================== detail -->

    <!-- fo:table-header repeats at the top of every page the table continues on, with no extension needed -->
    <xsl:template match="detail">
        <fo:block break-before="page">
            <xsl:call-template name="heading">
                <xsl:with-param name="id" select="'detail'"/>
            </xsl:call-template>
            <fo:block xsl:use-attribute-sets="paragraph"><xsl:value-of select="$t/@detailIntro"/></fo:block>

            <fo:table xsl:use-attribute-sets="data-table">
                <fo:table-column column-width="proportional-column-width(12.5)"/>
                <fo:table-column column-width="proportional-column-width(11.5)"/>
                <fo:table-column column-width="proportional-column-width(20)"/>
                <fo:table-column column-width="proportional-column-width(25.5)"/>
                <fo:table-column column-width="proportional-column-width(7)"/>
                <fo:table-column column-width="proportional-column-width(10)"/>
                <fo:table-column column-width="proportional-column-width(13.5)"/>
                <xsl:call-template name="table-header">
                    <xsl:with-param name="numeric-from" select="5"/>
                    <xsl:with-param name="padding" select="'1.5mm'"/>
                </xsl:call-template>
                <xsl:for-each select="region">
                    <fo:table-body>
                        <fo:table-row keep-together.within-page="always" keep-with-next.within-page="always">
                            <fo:table-cell number-columns-spanned="7" background-color="{$group}" font-weight="bold"
                                           padding="1.6mm 1.5mm">
                                <fo:block><xsl:value-of select="@header"/></fo:block>
                            </fo:table-cell>
                        </fo:table-row>
                        <xsl:for-each select="line">
                            <fo:table-row keep-together.within-page="always">
                                <xsl:call-template name="shade"/>
                                <xsl:call-template name="cell"><xsl:with-param name="text" select="@invoice"/><xsl:with-param name="padding" select="'1.5mm'"/></xsl:call-template>
                                <xsl:call-template name="cell"><xsl:with-param name="text" select="@date"/><xsl:with-param name="padding" select="'1.5mm'"/></xsl:call-template>
                                <xsl:call-template name="cell"><xsl:with-param name="text" select="@customer"/><xsl:with-param name="padding" select="'1.5mm'"/></xsl:call-template>
                                <xsl:call-template name="cell"><xsl:with-param name="text" select="@product"/><xsl:with-param name="padding" select="'1.5mm'"/></xsl:call-template>
                                <xsl:call-template name="number"><xsl:with-param name="text" select="@units"/><xsl:with-param name="padding" select="'1.5mm'"/></xsl:call-template>
                                <xsl:call-template name="number"><xsl:with-param name="text" select="@price"/><xsl:with-param name="padding" select="'1.5mm'"/></xsl:call-template>
                                <xsl:call-template name="number"><xsl:with-param name="text" select="@amount"/><xsl:with-param name="padding" select="'1.5mm'"/></xsl:call-template>
                            </fo:table-row>
                        </xsl:for-each>
                        <fo:table-row keep-together.within-page="always" font-weight="bold">
                            <xsl:call-template name="subtotal-cell">
                                <xsl:with-param name="text" select="@subtotal"/>
                                <xsl:with-param name="span" select="4"/>
                            </xsl:call-template>
                            <xsl:call-template name="subtotal-cell"><xsl:with-param name="text" select="@units"/><xsl:with-param name="align" select="'end'"/></xsl:call-template>
                            <xsl:call-template name="subtotal-cell"><xsl:with-param name="text" select="''"/></xsl:call-template>
                            <xsl:call-template name="subtotal-cell"><xsl:with-param name="text" select="@amount"/><xsl:with-param name="align" select="'end'"/></xsl:call-template>
                        </fo:table-row>
                    </fo:table-body>
                </xsl:for-each>
                <fo:table-body>
                    <fo:table-row xsl:use-attribute-sets="grand-row">
                        <fo:table-cell number-columns-spanned="4" padding="1.1mm 1.5mm">
                            <fo:block><xsl:value-of select="$t/@grandTotal"/></fo:block>
                        </fo:table-cell>
                        <xsl:call-template name="number"><xsl:with-param name="text" select="total/@units"/><xsl:with-param name="padding" select="'1.5mm'"/></xsl:call-template>
                        <xsl:call-template name="number"><xsl:with-param name="text" select="''"/><xsl:with-param name="padding" select="'1.5mm'"/></xsl:call-template>
                        <xsl:call-template name="number"><xsl:with-param name="text" select="total/@amount"/><xsl:with-param name="padding" select="'1.5mm'"/></xsl:call-template>
                    </fo:table-row>
                </fo:table-body>
            </fo:table>
        </fo:block>
    </xsl:template>

    <!-- ============================================================== matrix -->

    <xsl:template match="matrix">
        <xsl:call-template name="heading">
            <xsl:with-param name="id" select="'matrix'"/>
        </xsl:call-template>
        <fo:block xsl:use-attribute-sets="paragraph"><xsl:value-of select="$t/@matrixIntro"/></fo:block>

        <fo:table xsl:use-attribute-sets="data-table" font-size="7pt">
            <fo:table-column column-width="proportional-column-width(20)"/>
            <fo:table-column column-width="proportional-column-width(6.1538)" number-columns-repeated="13"/>
            <fo:table-header>
                <fo:table-row>
                    <fo:table-cell xsl:use-attribute-sets="header-cell" padding-left="1.2mm" padding-right="1.2mm">
                        <fo:block><xsl:value-of select="$t/@productColumn"/></fo:block>
                    </fo:table-cell>
                    <xsl:for-each select="month">
                        <fo:table-cell xsl:use-attribute-sets="header-cell" padding-left="1.2mm" padding-right="1.2mm"
                                       text-align="end">
                            <fo:block><xsl:value-of select="."/></fo:block>
                        </fo:table-cell>
                    </xsl:for-each>
                    <fo:table-cell xsl:use-attribute-sets="header-cell" padding-left="1.2mm" padding-right="1.2mm"
                                   text-align="end">
                        <fo:block><xsl:value-of select="$t/@totalColumn"/></fo:block>
                    </fo:table-cell>
                </fo:table-row>
            </fo:table-header>
            <fo:table-body>
                <xsl:for-each select="row">
                    <xsl:variable name="shaded" select="position() mod 2 = 0"/>
                    <fo:table-row keep-together.within-page="always">
                        <xsl:call-template name="shade"/>
                        <xsl:call-template name="cell">
                            <xsl:with-param name="text" select="@product"/>
                            <xsl:with-param name="padding" select="'1.2mm'"/>
                        </xsl:call-template>
                        <xsl:for-each select="amount">
                            <fo:table-cell xsl:use-attribute-sets="body-cell" padding-left="1.2mm" padding-right="1.2mm"
                                           text-align="end" wrap-option="no-wrap">
                                <xsl:if test="@quarter = 'true'">
                                    <xsl:attribute name="background-color">
                                        <xsl:choose>
                                            <xsl:when test="$shaded"><xsl:value-of select="$pink-shade"/></xsl:when>
                                            <xsl:otherwise><xsl:value-of select="$pink"/></xsl:otherwise>
                                        </xsl:choose>
                                    </xsl:attribute>
                                </xsl:if>
                                <fo:block><xsl:value-of select="."/></fo:block>
                            </fo:table-cell>
                        </xsl:for-each>
                        <fo:table-cell xsl:use-attribute-sets="body-cell" padding-left="1.2mm" padding-right="1.2mm"
                                       text-align="end" font-weight="bold">
                            <fo:block><xsl:value-of select="@total"/></fo:block>
                        </fo:table-cell>
                    </fo:table-row>
                </xsl:for-each>
                <fo:table-row xsl:use-attribute-sets="grand-row">
                    <xsl:call-template name="cell">
                        <xsl:with-param name="text" select="$t/@totalColumn"/>
                        <xsl:with-param name="padding" select="'1.2mm'"/>
                        
                    </xsl:call-template>
                    <xsl:for-each select="totals/amount">
                        <xsl:call-template name="number">
                            <xsl:with-param name="text" select="."/>
                            <xsl:with-param name="padding" select="'1.2mm'"/>
                            
                        </xsl:call-template>
                    </xsl:for-each>
                    <xsl:call-template name="number">
                        <xsl:with-param name="text" select="totals/@total"/>
                        <xsl:with-param name="padding" select="'1.2mm'"/>
                        
                    </xsl:call-template>
                </fo:table-row>
            </fo:table-body>
        </fo:table>
    </xsl:template>

    <!-- ============================================================== notes -->

    <xsl:template match="notes">
        <xsl:call-template name="heading">
            <xsl:with-param name="id" select="'notes'"/>
        </xsl:call-template>
        <fo:block xsl:use-attribute-sets="paragraph"><xsl:value-of select="p[1]"/></fo:block>
        <fo:list-block provisional-distance-between-starts="6mm" provisional-label-separation="2mm" space-after="3mm">
            <xsl:for-each select="bullet">
                <fo:list-item space-after="1.5mm">
                    <fo:list-item-label end-indent="label-end()">
                        <fo:block start-indent="2.5mm">&#8226;</fo:block>
                    </fo:list-item-label>
                    <fo:list-item-body start-indent="body-start()">
                        <fo:block text-align="justify"><xsl:value-of select="."/></fo:block>
                    </fo:list-item-body>
                </fo:list-item>
            </xsl:for-each>
        </fo:list-block>
        <fo:block xsl:use-attribute-sets="paragraph"><xsl:value-of select="p[2]"/></fo:block>
        <fo:block>
            <fo:basic-link external-destination="url('{$t/@dashboardUrl}')" color="{$crimson}"
                           fox:alt-text="{$t/@dashboardText}">
                <xsl:value-of select="$t/@dashboardText"/>
            </fo:basic-link>
        </fo:block>
        <!-- Kept whole on one page, centred in the text area, 12 mm below the link -->
        <fo:block-container keep-together.within-page="always" space-before="12mm" height="52mm">
            <fo:block text-align="center" font-size="0pt" line-height="1">
                <fo:external-graphic src="url('{/report/images/@tree}')" content-width="60mm" content-height="52mm"
                                     role="artifact"/>
            </fo:block>
        </fo:block-container>
    </xsl:template>

    <!-- ============================================================== table helpers -->

    <xsl:template name="table-header">
        <xsl:param name="numeric-from"/>
        <xsl:param name="padding"/>
        <fo:table-header>
            <fo:table-row>
                <xsl:for-each select="columns/column">
                    <fo:table-cell xsl:use-attribute-sets="header-cell" padding-left="{$padding}" padding-right="{$padding}">
                        <xsl:if test="position() &gt;= $numeric-from">
                            <xsl:attribute name="text-align">end</xsl:attribute>
                        </xsl:if>
                        <fo:block><xsl:value-of select="."/></fo:block>
                    </fo:table-cell>
                </xsl:for-each>
            </fo:table-row>
        </fo:table-header>
    </xsl:template>

    <!-- Every second row of a table is shaded -->
    <xsl:template name="shade">
        <xsl:if test="position() mod 2 = 0">
            <xsl:attribute name="background-color"><xsl:value-of select="$shade"/></xsl:attribute>
        </xsl:if>
    </xsl:template>

    <xsl:template name="cell">
        <xsl:param name="text"/>
        <xsl:param name="padding" select="'2mm'"/>
        <fo:table-cell xsl:use-attribute-sets="body-cell" padding-left="{$padding}" padding-right="{$padding}">
            <fo:block><xsl:value-of select="$text"/></fo:block>
        </fo:table-cell>
    </xsl:template>

    <xsl:template name="number">
        <xsl:param name="text"/>
        <xsl:param name="padding" select="'2mm'"/>
        <fo:table-cell xsl:use-attribute-sets="body-cell" padding-left="{$padding}" padding-right="{$padding}"
                       text-align="end" wrap-option="no-wrap">
            <fo:block><xsl:value-of select="$text"/></fo:block>
        </fo:table-cell>
    </xsl:template>

    <xsl:template name="subtotal-cell">
        <xsl:param name="text"/>
        <xsl:param name="span" select="1"/>
        <xsl:param name="align" select="'start'"/>
        <fo:table-cell number-columns-spanned="{$span}" text-align="{$align}" padding="1.1mm 1.5mm 3mm 1.5mm"
                       border-before-style="solid" border-before-width="0.8pt" border-before-color="{$pine}">
            <fo:block><xsl:value-of select="$text"/></fo:block>
        </fo:table-cell>
    </xsl:template>
</xsl:stylesheet>
