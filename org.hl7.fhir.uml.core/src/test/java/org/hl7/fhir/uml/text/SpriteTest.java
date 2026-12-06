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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Ellipse;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.source.SourceLine;
import org.junit.jupiter.api.Test;

/** Sprites: definitions, size, shapes, the library, the token and the line geometry (spec/sprites.md). */
class SpriteTest {

  private final TextMeasurer m = new JdkTextMeasurer();

  private static SpriteMarkupReader.Result parse(String svg) {
    return SpriteMarkupReader.parse("s", svg, SpriteSet.Budget.trusted());
  }

  private static Sprite sprite(String svg) {
    Sprite s = parse(svg).sprite();
    assertNotNull(s, svg);
    return s;
  }

  private static String dump(PathData p) {
    StringBuilder sb = new StringBuilder();
    for (PathData.Command c : p.commands()) {
      if (sb.length() > 0) {
        sb.append(' ');
      }
      sb.append(c.letter());
      for (int i = 0; i < c.args().length; i++) {
        double v = Math.round(c.args()[i] * 1000) / 1000.0;
        sb.append(i == 0 ? "" : ",").append(v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v));
      }
    }
    return sb.toString();
  }

  private static List<SourceLine> lines(String... l) {
    List<SourceLine> out = new java.util.ArrayList<>();
    for (int i = 0; i < l.length; i++) {
      out.add(new SourceLine(l[i], "f", i + 1));
    }
    return out;
  }

  private static <T> T within(SpriteSet set, java.util.function.Supplier<T> body) {
    return SpriteSet.within(set, body);
  }

  private static SpriteSet defined(String... l) {
    return SpriteSet.collect(lines(l), "f").set();
  }

  private TextLayout layout(String src, double size) {
    return TextBlockLayout.layout(CreoleParser.parseLabel(src), m, LayoutOptions.of(FontSpec.of(size), Align.LEFT));
  }

  // ---- size

  @Test
  void sizeComesFromTheViewBoxRoundedUp() {
    assertEquals(11, sprite("<svg viewBox=\"0 0 10.3 10.7\"><path d=\"M0 0\"/></svg>").width());
    assertEquals(11, sprite("<svg viewBox=\"0 0 10.3 10.7\"><path d=\"M0 0\"/></svg>").height());
    Sprite s = sprite("<svg width=\"20\" height=\"20\" viewBox=\"5 5 10 10\"><path d=\"M0 0\"/></svg>");
    assertEquals(10, s.width());
    assertEquals(10, s.height());
  }

  @Test
  void withoutAViewBoxTheAttributesGiveTheSize() {
    Sprite s = sprite("<svg width=\"12px\" height=\"14px\"><path d=\"M0 0\"/></svg>");
    assertEquals(12, s.width());
    assertEquals(14, s.height());
    assertEquals(50, sprite("<svg width=\"50%\" height=\"1\"/>").width());
  }

  @Test
  void anSvgWithoutASizeIsAnError() {
    assertNull(parse("<svg><path d=\"M0 0\"/></svg>").sprite());
    assertNull(parse("<svg width=\"10\"/>").sprite());
    assertNull(parse("<svg viewBox=\"0 0 10\"/>").sprite());
    assertNotNull(parse("<svg><path d=\"M0 0\"/></svg>").error());
  }

  // ---- shapes and paint

  @Test
  void onlyPathCircleAndEllipseAreDrawn() {
    Sprite s = sprite("<svg viewBox=\"0 0 10 10\"><rect width=\"5\" height=\"5\"/><polygon points=\"0,0 1,1\"/>"
        + "<path d=\"M0 0 H5 V5 H0 Z\"/><circle cx=\"5\" cy=\"5\" r=\"2\"/><ellipse cx=\"5\" cy=\"5\" rx=\"4\" ry=\"2\"/></svg>");
    List<Element> els = s.elements(0, 0, 1, Paint.BLACK, null);
    assertEquals(3, els.size());
    assertEquals("M0,0 L5,0 L5,5 L0,5", dump(((PathShape) els.get(0)).data()));
    Ellipse c = (Ellipse) els.get(1);
    assertEquals(2, c.rx(), 1e-9);
    assertEquals(0.5, c.stroke().width(), 1e-9); // a circle has an outline of its own fill colour
    assertEquals("M1,5 A4,2,0,0,1,5,3 A4,2,0,0,1,9,5 A4,2,0,0,1,5,7 A4,2,0,0,1,1,5", dump(((PathShape) els.get(2)).data()));
  }

  @Test
  void quadraticsBecomeCubicsAndCloseEmitsNothing() {
    Sprite s = sprite("<svg viewBox=\"0 0 10 10\"><path d=\"M5 5 Q6 6 7 5 T9 5 z m1 1 l1 1\"/></svg>");
    assertEquals("M5,5 C6,6,6,6,7,5 C8,4,8,4,9,5 M6,6 L7,7",
        dump(((PathShape) s.elements(0, 0, 1, Paint.BLACK, null).get(0)).data()));
  }

  @Test
  void relativeCommandsBecomeAbsoluteAndArcsKeepTheirFlags() {
    Sprite s = sprite("<svg viewBox=\"0 0 10 10\"><path d=\"M1 1h2v2l-1 1z m1 1a1 1 0 0 1 2 0\"/></svg>");
    assertEquals("M1,1 L3,1 L3,3 L2,4 M2,2 A1,1,0,0,1,4,2",
        dump(((PathShape) s.elements(0, 0, 1, Paint.BLACK, null).get(0)).data()));
  }

  @Test
  void groupTransformAndFillApplyToTheShapes() {
    Sprite s = sprite("<svg viewBox=\"0 0 10 10\"><g transform=\"translate(2 3) scale(2)\" fill=\"red\">"
        + "<path d=\"M1 1 L2 2\"/></g></svg>");
    PathShape p = (PathShape) s.elements(10, 20, 1.5, Paint.BLACK, null).get(0);
    assertEquals("M16,27.5 L19,30.5", dump(p.data()));
    assertEquals("#F00", p.fill().text());
  }

  @Test
  void colourRules() {
    Sprite s = sprite("<svg viewBox=\"0 0 10 10\"><path d=\"M0 0 L1 1\"/><path fill=\"currentColor\" d=\"M0 0\"/>"
        + "<path fill=\"none\" d=\"M0 0 L1 1\"/><path stroke=\"#0000ff\" stroke-width=\"2\" d=\"M0 0 L1 1\"/></svg>");
    List<Element> e = s.elements(0, 0, 1, Paint.of("#008000"), null);
    assertEquals("#008000", ((PathShape) e.get(0)).fill().text()); // the ink
    assertEquals("#FFF", ((PathShape) e.get(1)).fill().text()); // currentColor on a shape is white
    PathShape none = (PathShape) e.get(2);
    assertTrue(none.fill().isNone());
    assertEquals("#008000", none.stroke().paint().text()); // fill none draws a 0.5 outline in the ink
    assertEquals(0.5, none.stroke().width(), 1e-9);
    PathShape stroked = (PathShape) e.get(3);
    assertEquals("#00F", stroked.stroke().paint().text());
    assertEquals(2, stroked.stroke().width(), 1e-9);
    // the colour option replaces the ink and every explicit colour; blue is #00F as ink, #0000FE as a replacement
    List<Element> red = s.elements(0, 0, 1, Paint.BLACK, "#F00");
    assertEquals("#F00", ((PathShape) red.get(0)).fill().text());
    assertEquals("#F00", ((PathShape) red.get(3)).stroke().paint().text());
    assertEquals("#0000FE", ((PathShape) s.elements(0, 0, 1, Paint.BLACK, Sprite.BLUE).get(3)).stroke().paint().text());
  }

  @Test
  void colourOptionSpelling() {
    assertEquals("#00F", Sprite.colourOption("#0000ff"));
    assertEquals("#F00", Sprite.colourOption("#ff000080"));
    assertEquals("#F00", Sprite.colourOption("red"));
    assertEquals("none", Sprite.colourOption("transparent"));
    assertEquals("#FFF", Sprite.colourOption("nosuchcolour"));
  }

  // ---- definitions

  @Test
  void definitionsAreCollectedAndRemovedFromTheLines() {
    SpriteSet.Collected c = SpriteSet.collect(lines("@startuml", "sprite $a <svg viewBox=\"0 0 4 4\">",
        "<path d=\"M0 0 H4\"/>", "</svg>", "sprite b <svg viewBox=\"0 0 5 5\"><path d=\"M0 0\"/></svg>",
        "sprite $a <svg viewBox=\"0 0 6 6\"><path d=\"M0 0\"/></svg>", "agent X", "@enduml"), "f");
    assertTrue(c.issues().isEmpty());
    assertEquals(6, c.set().find("a").width()); // the later definition wins
    assertEquals(5, c.set().find("b").width());
    assertNull(c.set().find("A")); // names are case sensitive
    assertEquals(List.of("@startuml", "agent X", "@enduml"), c.lines().stream().map(SourceLine::text).toList());
  }

  @Test
  void definitionErrors() {
    List<Issue> dot = SpriteSet.collect(lines("sprite $a.b <svg viewBox=\"0 0 1 1\"></svg>"), "f").issues();
    assertEquals("Syntax Error?", dot.get(0).message());
    assertEquals(1, dot.get(0).line());
    assertEquals("Syntax Error?", SpriteSet.collect(lines("sprite $a <svg viewBox=\"0 0 1 1\">", "<path/>"), "f")
        .issues().get(0).message());
    assertTrue(SpriteSet.collect(lines("sprite $a <svg><path/></svg>"), "f").hasErrors());
    List<Issue> jar = SpriteSet.collect(lines("x", "sprite $a jar:archimate/no-such-thing"), "f").issues();
    assertEquals("Bundled sprite not found: archimate/no-such-thing", jar.get(0).message());
    assertEquals(2, jar.get(0).line());
    SpriteSet.Collected pixel = SpriteSet.collect(lines("sprite $g [2x2/16] {", "0123", "}"), "f");
    assertFalse(pixel.hasErrors());
    assertEquals(Issue.Severity.WARNING, pixel.issues().get(0).severity());
  }

  // ---- the ArchiMate library

  @Test
  void archimateLibraryHasTheSixtyOneSpritesAndEightAliases() {
    assertEquals(61 + 8, SpriteLibrary.archimateCount());
    Sprite bp = SpriteLibrary.archimate("business-process");
    assertEquals(20, bp.width());
    assertEquals(20, bp.height());
    assertEquals(21, SpriteLibrary.archimate("motivation-driver").height());
    assertNotNull(SpriteLibrary.archimate("technology-system-software"));
    assertEquals(SpriteLibrary.archimateSize("technology-systemsoftware")[0],
        SpriteLibrary.archimateSize("technology-system-software")[0]);
    for (String bad : List.of("Business-Process", "business_process", "business-process-", "archimate/business-process",
        "business-process.svg", "other-junction", "physical-distribution-network")) {
      assertNull(SpriteLibrary.archimate(bad), bad);
    }
  }

  @Test
  void everyLibrarySpriteParsesToItsRecordedSizeAndDrawsSomething() {
    assertEquals(61 + 8, SpriteLibrary.archimateNames().size());
    for (String n : SpriteLibrary.archimateNames()) {
      Sprite s = SpriteLibrary.archimate(n);
      assertEquals(SpriteLibrary.archimateSize(n)[0], s.width(), n);
      assertEquals(SpriteLibrary.archimateSize(n)[1], s.height(), n);
      assertFalse(s.elements(0, 0, 1, Paint.BLACK, null).isEmpty(), n);
    }
  }

  @Test
  void businessProcessMatchesTheReferenceDrawing() {
    // the oracle draws jar:archimate/business-process from M73.694,13.5 in a diagram, the box being at x 60 (TXT-15-sprite-archimate/b-stereotype)
    PathShape p = (PathShape) SpriteLibrary.archimate("business-process").elements(0, 0, 1, Paint.BLACK, null).get(0);
    assertTrue(dump(p.data()).startsWith("M13.729,3.5 A0.5,0.5,0,0,0,13.401,3.975 "), dump(p.data()).substring(0, 40));
  }

  // ---- the token

  @Test
  void tokenOptionsAndLiteralForms() {
    SpriteSet set = defined("sprite $s <svg viewBox=\"0 0 10 10\"><path d=\"M0 0\"/></svg>");
    within(set, () -> {
      assertEquals(1, runs("<$s>").size());
      TextStyle.Icon i = runs("<$s{scale=2}>").get(0).style().icon();
      assertEquals(2, i.scale(), 1e-9);
      assertEquals(2.5, runs("<$s,scale=2.5>").get(0).style().icon().scale(), 1e-9);
      assertEquals("#F00", runs("<$s,color=red>").get(0).style().icon().color());
      TextStyle.Icon both = runs("<$s{scale=2,color=red}>").get(0).style().icon();
      assertEquals("#F00", both.color());
      assertEquals(2, both.scale(), 1e-9);
      assertEquals(0, runs("<$s,scale=0>").get(0).style().icon().scale(), 1e-9);
      // not tokens: the characters stay
      for (String lit : List.of("<$s,scale=big>", "<$s,scale=-1>", "<$s,foo=bar>", "<$s{scale=2}{color=red}>", "<$s >",
          "< $s>")) {
        List<Run> r = runs(lit);
        assertEquals(1, r.size(), lit);
        assertNull(r.get(0).style().icon(), lit);
        assertEquals(lit, r.get(0).text(), lit);
      }
      // a well-formed token with an undefined (or wrongly cased) name is dropped, its blank kept
      assertEquals(" x", runs("<$nosuch> x").get(0).text());
      assertEquals(" x", runs("<$S> x").get(0).text());
      return null;
    });
    // outside a scope there are no sprites at all
    assertEquals(" x", runs("<$s> x").get(0).text());
  }

  private static List<Run> runs(String s) {
    return ((RichText.Line) CreoleParser.parseLabel(s).blocks().get(0)).runs();
  }

  // ---- line geometry

  @Test
  void aSpriteIsOneAtomScaledByFontSizeOver13() {
    SpriteSet set = defined("sprite $s <svg viewBox=\"0 0 10 10\"><path d=\"M0 0\"/></svg>");
    within(set, () -> {
      TextLayout t = layout("<$s>", 14);
      assertEquals(10.769, t.width(), 0.001);
      assertEquals(10.769, t.height(), 0.001); // a line of only sprites is as high as they are
      TextLayout x = layout("<$s> X", 14);
      assertEquals(10.769 + 4.430 + 8.764 - 0.0, x.width(), 0.01);
      assertEquals(16.488, x.height(), 0.001);
      // the sprite's bottom is on the bottom of the line: top = baseline + descent - H * s
      TextLayout.Text sp = x.texts().get(0);
      assertTrue(sp.isIcon());
      assertEquals(x.height() - 10.769, sp.iconTop(), 0.001);
      assertEquals(21.538, layout("<$s{scale=2}>", 14).width() , 0.001);
      return null;
    });
  }

  @Test
  void aTallSpriteLiftsTheBaseline() {
    SpriteSet set = defined("sprite $s <svg viewBox=\"0 0 16 16\"><path d=\"M0 0\"/></svg>");
    within(set, () -> {
      TextLayout t = layout("X <$s>", 14);
      assertEquals(17.231, t.height(), 0.001);
      TextLayout.Text x = t.texts().get(0);
      assertEquals(14.278, x.baseline(), 0.001);
      return null;
    });
  }
}
