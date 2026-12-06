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
package org.hl7.fhir.uml.text;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * The text runs of an SVG as the font-metrics sidecar counts them (decision 1433): every SVG {@code text} element in
 * document order ({@link #textElements}), with its content and the font its attributes name. The sidecar writer, its reader and the SVG
 * evidence all use this one reading, so a run index means the same element everywhere.
 */
public final class SvgTextRuns {
  private SvgTextRuns() {}

  /**
   * One text element: its position among the SVG's text elements, its content, its font (null if unreadable) and its
   * {@code textLength} attribute as written: null when absent, so an empty attribute stays visible to the writer's
   * check.
   */
  public record Run(int index, String text, FontSpec font, String textLength) {}

  /** The runs of an SVG document. */
  public static List<Run> read(byte[] svg) throws IOException {
    Document doc;
    try {
      DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
      f.setNamespaceAware(true);
      f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      f.setXIncludeAware(false);
      f.setExpandEntityReferences(false);
      javax.xml.parsers.DocumentBuilder builder = f.newDocumentBuilder();
      builder.setErrorHandler(new org.xml.sax.helpers.DefaultHandler() {
        @Override
        public void fatalError(org.xml.sax.SAXParseException e) throws SAXException {
          throw e; // no console output: the caller reports it
        }
      });
      doc = builder.parse(new ByteArrayInputStream(svg));
    } catch (SAXException | ParserConfigurationException e) {
      throw new IOException("cannot parse SVG: " + e.getMessage(), e);
    }
    return read(doc.getDocumentElement());
  }

  /** The SVG namespace. */
  public static final String SVG_NAMESPACE = "http://www.w3.org/2000/svg";

  /**
   * The {@code text} elements below an element, in document order: local name {@code text} in the SVG namespace (with
   * or without a prefix) or in no namespace. A run index is a position in this list.
   */
  public static List<Element> textElements(Element root) {
    NodeList all = root.getElementsByTagName("*");
    List<Element> out = new ArrayList<>();
    for (int i = 0; i < all.getLength(); i++) {
      Element e = (Element) all.item(i);
      String local = e.getLocalName() == null ? e.getTagName() : e.getLocalName();
      String ns = e.getNamespaceURI();
      if (local.equals("text") && (ns == null || ns.equals(SVG_NAMESPACE))) {
        out.add(e);
      }
    }
    return out;
  }

  /** The runs below an element. */
  public static List<Run> read(Element root) {
    List<Element> nodes = textElements(root);
    List<Run> runs = new ArrayList<>(nodes.size());
    for (int i = 0; i < nodes.size(); i++) {
      Element e = nodes.get(i);
      FontSpec font;
      try {
        font = font(e);
      } catch (IllegalArgumentException unreadable) { // includes NumberFormatException
        font = null;
      }
      runs.add(new Run(i, e.getTextContent(), font, e.hasAttribute("textLength") ? e.getAttribute("textLength") : null));
    }
    return runs;
  }

  /** The line breaks that split one text element into several laid-out lines. */
  public static final String LINE_BREAKS = "\n\r\u000b\u000c\u0085\u2028\u2029";

  /** Whether the text holds a line break. */
  public static boolean multiLine(String text) {
    return text.chars().anyMatch(c -> LINE_BREAKS.indexOf(c) >= 0);
  }

  /** The text with its line breaks removed. */
  public static String withoutLineBreaks(String text) {
    StringBuilder b = new StringBuilder(text.length());
    text.chars().filter(c -> LINE_BREAKS.indexOf(c) < 0).forEach(c -> b.append((char) c));
    return b.toString();
  }

  /**
   * The font of a text element: the first family of {@code font-family} (sans-serif when absent), {@code font-size}
   * with an optional {@code px} (13 when absent), bold for {@code bold} or {@code 700}, italic for {@code italic}.
   */
  public static FontSpec font(Element text) {
    String family = firstFontFamily(text.getAttribute("font-family"));
    String size = text.getAttribute("font-size").replaceFirst("px$", "");
    return new FontSpec(family.isEmpty() ? "sans-serif" : family, size.isEmpty() ? 13 : Double.parseDouble(size),
        Set.of("bold", "700").contains(text.getAttribute("font-weight")),
        text.getAttribute("font-style").equals("italic"));
  }

  /** The first family of a CSS family list, without its quotes. */
  public static String firstFontFamily(String css) {
    String family = css.strip();
    if (!family.isEmpty() && (family.charAt(0) == '"' || family.charAt(0) == '\'')) {
      int close = family.indexOf(family.charAt(0), 1);
      if (close > 0) {
        return family.substring(1, close).strip();
      }
    }
    int comma = family.indexOf(',');
    return comma < 0 ? family : family.substring(0, comma).strip();
  }
}
