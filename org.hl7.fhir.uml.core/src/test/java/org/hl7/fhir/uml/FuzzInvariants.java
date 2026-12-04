/*
 * MIT License
 *
 * Copyright (c) 2026 java-uml-renderer contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package org.hl7.fhir.uml;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.hl7.fhir.uml.svg.LinkPolicy;
import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

/**
 * What must hold for every output of {@link UmlRenderer#render} (WP-7.2): no internal error, issues well formed,
 * every image well-formed XML (JDK parser, DTDs refused), no script or foreign content, no event attributes, no
 * external references, links only as {@link LinkPolicy} allows, no NaN or Infinity in numeric attributes, sane size.
 * Returns violations as short strings; an empty list means the result is acceptable. Family-agnostic.
 */
final class FuzzInvariants {

  /** Characters of one image beyond which the output is called a memory hazard. */
  static final int MAX_IMAGE_CHARS = 100_000_000;
  /** Root width or height beyond which the output is called degenerate. */
  static final double MAX_DIMENSION = 1e7;

  private static final Set<String> FORBIDDEN_ELEMENTS = Set.of("script", "foreignobject", "iframe", "object", "embed",
      "audio", "video", "canvas", "link", "meta", "handler", "listener", "animate", "set", "animatetransform",
      "animatemotion", "image", "feimage", "a:script");
  /**
   * The one {@code <image>} the library writes: a material icon (docs/spec/material.md section 5, decision 1355). Its
   * href is a base64 data URI whose decoded text is exactly an svg of one path in one colour, nothing else.
   */
  private static final Pattern ICON_HREF = Pattern.compile("^data:image/svg\\+xml;base64,([A-Za-z0-9+/]+={0,2})$");
  private static final Pattern ICON_SVG = Pattern.compile("^<svg xmlns=\"http://www\\.w3\\.org/2000/svg\" "
      + "viewBox=\"0 0 24 24\" width=\"24\" height=\"24\" fill=\"#[0-9a-f]{6}\"><path d=\"[MmLlHhVvCcSsQqTtAaZz0-9 ,.eE+-]*\"/></svg>$");
  private static final Set<String> NUMERIC_ATTRS = Set.of("x", "y", "x1", "y1", "x2", "y2", "cx", "cy", "r", "rx", "ry",
      "width", "height", "d", "points", "transform", "viewbox", "font-size", "stroke-width", "textlength", "dx", "dy",
      "opacity", "fill-opacity", "stroke-opacity", "stroke-dasharray", "offset", "stddeviation", "stroke-miterlimit",
      "stroke-dashoffset");
  private static final Pattern BAD_NUMBER = Pattern.compile("(?i)(?<![a-z])(nan|-?infinity)(?![a-z])");
  private static final Pattern CSS_URL = Pattern.compile("(?i)url\\s*\\(\\s*(['\"]?)\\s*([^)]*)");

  private FuzzInvariants() {
  }

  /** All violations of one result. */
  static List<String> check(RenderResult result) {
    List<String> v = new ArrayList<>();
    for (Issue i : result.issues()) {
      // "empty participant body" is a deliberate message (the oracle's wording), not a contained failure
      String low = i.message().toLowerCase(Locale.ROOT);
      if (low.contains("internal error") && !low.startsWith("internal error: empty participant body")) {
        v.add("internal error: " + clip(i.toString()));
      }
      if (i.message().isBlank()) {
        v.add("blank issue message");
      }
    }
    if (!result.hasErrors() && result.images().isEmpty()) {
      // every block ends as an image or an error; a source with no @start block gives neither, which is fine
      // (the splitter reports it), so nothing to check here
    }
    for (RenderedImage image : result.images()) {
      v.addAll(checkImage(image));
    }
    return v;
  }

  /** The violations of one image. */
  static List<String> checkImage(RenderedImage image) {
    List<String> v = new ArrayList<>();
    String svg = image.svg();
    String name = image.name();
    if (name == null || name.length() <= 4 || name.contains("/") || name.contains("\\") || name.equals("...svg")
        || name.chars().anyMatch(c -> c < 0x20 || c == 0x7f) || !name.endsWith(".svg")) {
      v.add("unsafe image name: " + clip(String.valueOf(name)));
    }
    if (svg.length() > MAX_IMAGE_CHARS) {
      v.add("image has " + svg.length() + " chars");
    }
    Document doc;
    try {
      doc = parse(svg);
    } catch (Exception e) {
      v.add("not well-formed XML (" + name + "): " + clip(String.valueOf(e.getMessage())));
      return v;
    }
    Element root = doc.getDocumentElement();
    if (!"svg".equals(root.getLocalName())) {
      v.add("root element is " + root.getTagName());
    }
    for (String dim : new String[] {"width", "height"}) {
      String a = root.getAttribute(dim);
      if (!a.isEmpty()) {
        try {
          double d = Double.parseDouble(a.replaceAll("[a-z%]+$", ""));
          if (!Double.isFinite(d) || d < 0 || d > MAX_DIMENSION) {
            v.add("root " + dim + " is " + a);
          }
        } catch (NumberFormatException e) {
          v.add("root " + dim + " is not a number: " + a);
        }
      }
    }
    walk(root, v);
    return v;
  }

  private static void walk(Node n, List<String> v) {
    if (v.size() > 20) {
      return;
    }
    if (n.getNodeType() == Node.PROCESSING_INSTRUCTION_NODE && !"xml".equalsIgnoreCase(n.getNodeName())) {
      v.add("processing instruction " + n.getNodeName());
    }
    if (n.getNodeType() == Node.ELEMENT_NODE) {
      Element e = (Element) n;
      String local = (e.getLocalName() == null ? e.getTagName() : e.getLocalName()).toLowerCase(Locale.ROOT);
      if (FORBIDDEN_ELEMENTS.contains(local) && !(local.equals("image") && isIconImage(e))) {
        v.add("forbidden element <" + e.getTagName() + ">");
      }
      if (local.equals("use") || local.equals("style")) {
        checkElementSpecial(e, local, v);
      }
      NamedNodeMap attrs = e.getAttributes();
      for (int i = 0; i < attrs.getLength(); i++) {
        checkAttribute((Attr) attrs.item(i), local, v);
      }
    }
    for (Node c = n.getFirstChild(); c != null; c = c.getNextSibling()) {
      walk(c, v);
    }
  }

  /** True for an {@code <image>} that is a material icon: the data URI of {@link #ICON_SVG}, and no other attribute but its box. */
  private static boolean isIconImage(Element e) {
    String href = hrefOf(e);
    if (href == null || e.getChildNodes().getLength() != 0) {
      return false;
    }
    NamedNodeMap attrs = e.getAttributes();
    for (int i = 0; i < attrs.getLength(); i++) {
      String a = attrs.item(i).getNodeName();
      if (!Set.of("width", "height", "x", "y", "xlink:href").contains(a)) {
        return false;
      }
    }
    var m = ICON_HREF.matcher(href);
    if (!m.matches()) {
      return false;
    }
    try {
      String svg = new String(java.util.Base64.getDecoder().decode(m.group(1)), java.nio.charset.StandardCharsets.UTF_8);
      return ICON_SVG.matcher(svg).matches();
    } catch (IllegalArgumentException ex) {
      return false;
    }
  }

  private static void checkElementSpecial(Element e, String local, List<String> v) {
    if (local.equals("use")) {
      String href = hrefOf(e);
      if (href != null && !href.startsWith("#")) {
        v.add("<use> with a non-fragment reference: " + clip(href));
      }
    } else {
      checkCss(e.getTextContent(), "<style>", v);
    }
  }

  private static String hrefOf(Element e) {
    String h = e.getAttribute("href");
    if (h.isEmpty()) {
      h = e.getAttributeNS("http://www.w3.org/1999/xlink", "href");
    }
    return h.isEmpty() ? null : h;
  }

  private static void checkAttribute(Attr a, String element, List<String> v) {
    String name = a.getName().toLowerCase(Locale.ROOT);
    String local = a.getLocalName() == null ? name : a.getLocalName().toLowerCase(Locale.ROOT);
    String value = a.getValue();
    if (local.startsWith("on") && !name.startsWith("xmlns")) {
      v.add("event attribute " + a.getName() + " on <" + element + ">");
    }
    if (local.equals("href")) {
      // an empty target is how a refused link is written (the anchor and its text stay)
      if ("image".equals(element) && isIconImage(a.getOwnerElement())) {
        return; // the icon's own data URI: judged whole by isIconImage
      }
      if (!value.isEmpty() && !LinkPolicy.isAllowed(value)) {
        v.add("link not allowed by LinkPolicy: " + clip(value));
      } else if (!"a".equals(element) && !"use".equals(element)) {
        v.add("href on <" + element + ">: " + clip(value));
      }
    }
    if (local.equals("src") || local.equals("srcset") || local.equals("action") || local.equals("formaction")
        || local.equals("data") && !"a".equals(element)) {
      v.add("external-reference attribute " + a.getName() + " on <" + element + ">");
    }
    String squeezed = value.replaceAll("[\\s\\x00-\\x1f]", "").toLowerCase(Locale.ROOT);
    boolean isHref = local.equals("href");
    if (!local.equals("title") && !local.equals("alt") && !local.startsWith("data-")) {
      // a link target is judged by its scheme (the start); anything else by whether the text appears at all
      boolean script = isHref ? squeezed.startsWith("javascript:") || squeezed.startsWith("vbscript:")
          || squeezed.startsWith("data:") : squeezed.contains("javascript:") || squeezed.contains("vbscript:")
              || squeezed.startsWith("data:text/html");
      if (script) {
        v.add("script scheme in attribute " + a.getName() + ": " + clip(value));
      }
    }
    if (name.equals("style") || value.toLowerCase(Locale.ROOT).contains("url(")) {
      checkCss(value, "attribute " + a.getName(), v);
    }
    if (NUMERIC_ATTRS.contains(local) && BAD_NUMBER.matcher(value).find()) {
      v.add("NaN/Infinity in " + a.getName() + " on <" + element + ">: " + clip(value));
    }
  }

  private static void checkCss(String css, String where, List<String> v) {
    String low = css.toLowerCase(Locale.ROOT);
    if (low.contains("@import") || low.contains("expression(") || low.contains("javascript:")
        || low.contains("-moz-binding")) {
      v.add("unsafe CSS in " + where + ": " + clip(css));
    }
    var m = CSS_URL.matcher(css);
    while (m.find()) {
      if (!m.group(2).startsWith("#")) {
        v.add("CSS url() that is not a fragment in " + where + ": " + clip(m.group()));
      }
    }
  }

  private static Document parse(String svg) throws Exception {
    DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
    f.setNamespaceAware(true);
    f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
    f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
    f.setXIncludeAware(false);
    f.setExpandEntityReferences(false);
    DocumentBuilder b = f.newDocumentBuilder();
    b.setErrorHandler(new org.xml.sax.helpers.DefaultHandler());
    return b.parse(new InputSource(new StringReader(svg)));
  }

  static String clip(String s) {
    String t = s.replaceAll("[\\p{Cntrl}]", "?");
    return t.length() > 160 ? t.substring(0, 160) + "..." : t;
  }
}
