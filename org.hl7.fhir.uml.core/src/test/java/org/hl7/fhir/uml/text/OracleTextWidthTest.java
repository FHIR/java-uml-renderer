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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Acceptance check for WP-1.4: text measured by {@link JdkTextMeasurer} agrees with the
 * {@code textLength} written in the stored official output of the defaults probes within 0.5 px.
 * Official output depends on the fonts of the machine it was made on (recorded in oracle.json), so
 * the check is skipped when the data is absent.
 */
class OracleTextWidthTest {

  private static final double TOLERANCE = 0.5;
  private static final Path DEFAULTS = Path.of("..", "testdata", "features", "defaults");

  private final TextMeasurer measurer = new JdkTextMeasurer();

  private static Document parse(Path p) throws Exception {
    DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
    f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
    f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
    f.setNamespaceAware(false);
    DocumentBuilder b = f.newDocumentBuilder();
    return b.parse(p.toFile());
  }

  private static List<Path> svgs() throws IOException {
    Assumptions.assumeTrue(Files.isDirectory(DEFAULTS), "testdata/features/defaults not present");
    try (Stream<Path> s = Files.walk(DEFAULTS)) {
      return s.filter(p -> p.toString().endsWith(".svg")).sorted().toList();
    }
  }

  private static boolean latinOnly(String s) {
    for (int i = 0; i < s.length(); i++) {
      if (s.charAt(i) > 0x7E || s.charAt(i) < 0x20) {
        return false;
      }
    }
    return true;
  }

  @Test
  void measuredWidthsMatchStoredTextLength() throws Exception {
    int checked = 0;
    List<String> failures = new ArrayList<>();
    for (Path svg : svgs()) {
      Document doc = parse(svg);
      NodeList nodes = doc.getElementsByTagName("text");
      for (int i = 0; i < nodes.getLength(); i++) {
        Element e = (Element) nodes.item(i);
        String tl = e.getAttribute("textLength");
        String content = e.getTextContent();
        if (tl.isEmpty() || content.isEmpty() || !latinOnly(content)) {
          continue;
        }
        double size = Double.parseDouble(e.getAttribute("font-size"));
        String family = e.getAttribute("font-family");
        boolean bold = "700".equals(e.getAttribute("font-weight")) || "bold".equals(e.getAttribute("font-weight"));
        boolean italic = "italic".equals(e.getAttribute("font-style"));
        FontSpec font = new FontSpec(family.isEmpty() ? "sans-serif" : family, size, bold, italic);
        double expected = Double.parseDouble(tl);
        double actual = measurer.width(content, font);
        checked++;
        if (Math.abs(expected - actual) > TOLERANCE) {
          if (failures.size() < 12) {
            FontEvidence.comparedMeasurement(FontEvidence.measurement(content, font, measurer, Double.toString(actual))
                + " expected width=" + expected);
          }
          failures.add(svg.getParent().getParent().getFileName() + "/" + svg.getFileName()
              + " '" + content + "' " + font + " expected " + expected + " got " + actual);
        }
      }
    }
    assertTrue(checked > 500, "expected many text probes, checked " + checked);
    assertTrue(failures.isEmpty(), failures.size() + " of " + checked + " differ:\n" + String.join("\n", failures.subList(0, Math.min(15, failures.size()))));
  }

  @Test
  void lineHeightsMatchSpec() {
    assertEquals(16.488, measurer.lineHeight(FontSpec.of(14)), 0.001);
    assertEquals(15.311, measurer.lineHeight(FontSpec.of(13)), 0.001);
    assertEquals(23.555, measurer.lineHeight(FontSpec.of(20)), 0.001);
    assertEquals(11.777, measurer.lineHeight(FontSpec.of(10)), 0.001);
    // baseline of a head label: 7 padding + ascent = 20.535 (spec section 4.1)
    assertEquals(13.535, measurer.ascent(FontSpec.of(14)), 0.001);
  }

  @Test
  void namedFontWidthsMatchSpec() {
    assertEquals(32.724, measurer.width("Alice", FontSpec.of(14)), 0.001);
    assertEquals(30.345, measurer.width("Alice", new FontSpec("Arial", 14, false, false)), 0.001);
    assertEquals(42.144, measurer.width("Alice", new FontSpec("Courier", 14, false, false)), 0.001);
    assertEquals(
        measurer.width("Alice", FontSpec.of(14)),
        measurer.width("Alice", new FontSpec("NoSuchFontXyz", 14, false, false)),
        0.001);
    assertEquals(7.827 * 4, measurer.width("aaaa", new FontSpec("monospaced", 13, false, false)), 0.01);
  }
}
