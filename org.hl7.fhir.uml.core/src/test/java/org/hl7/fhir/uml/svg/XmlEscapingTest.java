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
package org.hl7.fhir.uml.svg;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Random;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.hl7.fhir.uml.draw.Anchor;
import org.hl7.fhir.uml.draw.Decoration;
import org.hl7.fhir.uml.draw.DisplayList;
import org.hl7.fhir.uml.draw.Group;
import org.hl7.fhir.uml.draw.Markers;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.TextRun;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Property-style tests: random hostile strings must always give well-formed XML that round-trips. */
class XmlEscapingTest {

  private static final String NASTY = "<>&\"'\t\n\r]]>\u0000\u0001\u000B￾￿𐀀\uDFFF"
      + "é漢😀 ;#x";

  private static String random(Random r) {
    StringBuilder sb = new StringBuilder();
    int n = r.nextInt(40);
    for (int i = 0; i < n; i++) {
      switch (r.nextInt(4)) {
        case 0 -> sb.append(NASTY.charAt(r.nextInt(NASTY.length())));
        case 1 -> sb.append((char) r.nextInt(0x10000));
        case 2 -> sb.append((char) (32 + r.nextInt(95)));
        default -> sb.appendCodePoint(r.nextInt(0x10FFFF + 1));
      }
    }
    return sb.toString();
  }

  /** What a parser should see: invalid characters replaced by U+FFFD, everything else unchanged. */
  private static String expectedAfterRoundTrip(String s) {
    StringBuilder sb = new StringBuilder();
    int i = 0;
    while (i < s.length()) {
      int c = s.codePointAt(i);
      i += Character.charCount(c);
      sb.appendCodePoint(Xml.isXmlChar(c) ? c : 0xFFFD);
    }
    return sb.toString();
  }

  private static Document parse(String xml) throws Exception {
    DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
    f.setNamespaceAware(true);
    f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
    f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
    DocumentBuilder b = f.newDocumentBuilder();
    return b.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
  }

  @Test
  void textAndAttributeRoundTrip() throws Exception {
    Random r = new Random(20261202L);
    for (int i = 0; i < 3000; i++) {
      String s = random(r);
      String xml = "<a v=\"" + Xml.attribute(s) + "\">" + Xml.text(s) + "</a>";
      Document d = parse(xml);
      String want = expectedAfterRoundTrip(s);
      assertEquals(want, d.getDocumentElement().getAttribute("v"), "attribute, case " + i);
      assertEquals(want.replace("\r\n", "\n"), d.getDocumentElement().getTextContent()
          .replace("\r\n", "\n"), "text, case " + i);
    }
  }

  @Test
  void noRawMarkupSurvives() {
    Random r = new Random(7L);
    for (int i = 0; i < 2000; i++) {
      String s = random(r);
      String t = Xml.text(s);
      String a = Xml.attribute(s);
      assertFalse(t.contains("<"));
      assertFalse(t.contains(">"));
      assertFalse(a.contains("<") || a.contains(">") || a.contains("\"") || a.contains("'"));
      assertFalse(a.contains("\t") || a.contains("\n") || a.contains("\r"));
      // every ampersand starts an entity or character reference
      assertFalse(t.replaceAll("&(amp|lt|gt|#13);", "").contains("&"));
      assertFalse(a.replaceAll("&(amp|lt|gt|quot|apos|#9|#10|#13);", "").contains("&"));
    }
  }

  @Test
  void wholeDocumentIsWellFormedForHostileInput() throws Exception {
    Random r = new Random(99L);
    for (int i = 0; i < 500; i++) {
      String s = random(r);
      TextRun run = new TextRun(1, 2, s, s, 12, Paint.BLACK, false, false, Decoration.NONE, 5);
      Anchor a = new Anchor("x/" + s.replace("\\", "").replace(":", ""), s, s, List.of(run));
      Group g = new Group(Markers.of(s).qualifiedName(s).entityUid(s).ends(s, s).linkType(s)
          .visibilityModifier(s).id(s).sourceLine(i), s, List.of(a));
      DisplayList dl = new DisplayList(s, 10, 10, Paint.WHITE, List.of(g));
      String svg = SvgWriter.write(dl, SvgOptions.defaults().withIdPrefix(s)).text();
      Document d = parse(svg);
      NodeList scripts = d.getElementsByTagName("script");
      assertEquals(0, scripts.getLength());
      Element root = d.getDocumentElement();
      assertEquals("svg", root.getLocalName());
    }
  }

  @Test
  void invalidCharactersBecomeReplacement() {
    assertEquals("a�b�c�", Xml.text("a\u0001b\uD800c￿"));
    assertEquals("😀", Xml.text("😀"));
  }
}
