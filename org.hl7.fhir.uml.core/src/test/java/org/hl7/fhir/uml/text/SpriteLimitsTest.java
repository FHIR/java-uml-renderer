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

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderResult;
import org.hl7.fhir.uml.UmlRenderer;
import org.hl7.fhir.uml.source.SourceLine;
import org.junit.jupiter.api.Test;

/**
 * Sprites from untrusted input (decision 1317): the bounds on definitions and uses, numbers out of range, comments and
 * nesting, the time of each scan on hostile text, and the scope of a diagram that mixes definition kinds. The time
 * bounds are generous (seconds for what takes milliseconds): they catch a quadratic scan, which takes minutes.
 */
class SpriteLimitsTest {

  private static final Duration SECONDS_10 = Duration.ofSeconds(10);

  private static final String CIRCLE = "<svg viewBox=\"0 0 10 10\"><circle cx=\"5\" cy=\"5\" r=\"5\" fill=\"#123456\"/></svg>";

  private static List<SourceLine> lines(String... l) {
    List<SourceLine> out = new ArrayList<>();
    for (int i = 0; i < l.length; i++) {
      out.add(new SourceLine(l[i], "f", i + 1));
    }
    return out;
  }

  private static SpriteSet.Collected collect(String... l) {
    return SpriteSet.collect(lines(l), "f");
  }

  private static SpriteMarkupReader.Result parse(String svg) {
    return SpriteMarkupReader.parse("s", svg, SpriteSet.Budget.trusted());
  }

  private static RenderResult render(String source) {
    return UmlRenderer.builder().build().render(RenderRequest.of(source));
  }

  private static RenderResult render(String source, Limits limits) {
    return UmlRenderer.builder().limits(limits).build().render(RenderRequest.of(source));
  }

  private static long errors(RenderResult r) {
    return r.issues().stream().filter(Issue::isError).count();
  }

  /** A path with {@code n} line segments. */
  private static String path(int n) {
    StringBuilder d = new StringBuilder("M0 0");
    for (int i = 0; i < n; i++) {
      d.append(" L").append(i % 9).append(' ').append(i % 7);
    }
    return "<svg viewBox=\"0 0 10 10\"><path d=\"" + d + "\"/></svg>";
  }

  // ---- bounds on definitions and uses

  @Test
  void repeatedUsesOfAComplexSpriteAreBoundedByTheWorkLimit() {
    // work limit = max(1000, maxOutputChars / 128) = 8192 here; each use of the 600-segment sprite costs about 600
    Limits lim = Limits.defaults().withMaxOutputChars(1 << 20);
    String def = "sprite $s " + path(600) + "\n";
    StringBuilder few = new StringBuilder("@startuml\n" + def + "A -> B : x");
    for (int i = 0; i < 5; i++) {
      few.append(" <$s>");
    }
    RenderResult ok = render(few + "\n@enduml\n", lim);
    assertEquals(0, errors(ok), ok.issues().toString());
    assertEquals(1, ok.images().size());
    StringBuilder many = new StringBuilder("@startuml\n" + def + "A -> B : x");
    for (int i = 0; i < 100; i++) {
      many.append(" <$s>");
    }
    RenderResult bad = render(many + "\n@enduml\n", lim);
    assertTrue(bad.images().isEmpty());
    assertTrue(bad.issues().stream().anyMatch(i -> i.isError() && i.message().contains("sprites used")),
        bad.issues().toString());
  }

  @Test
  void theUseBoundHoldsInEveryFamilyThatHasText() {
    Limits lim = Limits.defaults().withMaxOutputChars(1 << 20);
    String def = "sprite $s " + path(600) + "\n";
    StringBuilder refs = new StringBuilder();
    for (int i = 0; i < 100; i++) {
      refs.append(" <$s>");
    }
    String[] bodies = {"class A\nnote right of A : x" + refs, "rectangle R\nnote right of R : x" + refs,
        ":a" + refs + ";", "A --> B : x" + refs};
    for (String b : bodies) {
      RenderResult r = render("@startuml\n" + def + b + "\n@enduml\n", lim);
      assertTrue(r.images().isEmpty(), b);
      assertTrue(r.issues().stream().anyMatch(Issue::isError), b);
    }
  }

  @Test
  void aDefinitionOverTheWorkLimitIsAnError() {
    Limits lim = Limits.defaults().withMaxOutputChars(1 << 20); // 8192 shapes and segments in all
    SpriteSet.Collected c = SpriteSet.collect(lines("sprite $big " + path(9000)), "f", lim,
        SpriteSet.deadline(System.nanoTime(), lim));
    assertTrue(c.hasErrors());
    assertTrue(c.issues().get(0).message().contains("too complex"), c.issues().toString());
    assertTrue(c.set().isEmpty());
  }

  @Test
  void manyDefinitionsAreBoundedInAll() {
    Limits lim = Limits.defaults().withMaxOutputChars(1 << 20);
    List<String> l = new ArrayList<>();
    for (int i = 0; i < 20; i++) {
      l.add("sprite $s" + i + " " + path(1000));
    }
    SpriteSet.Collected c = SpriteSet.collect(lines(l.toArray(new String[0])), "f", lim,
        SpriteSet.deadline(System.nanoTime(), lim));
    assertTrue(c.hasErrors());
  }

  @Test
  void aSingleHugePathStopsAtTheBound() {
    // the path is not read past the bound: 2 million segments are refused without building them
    StringBuilder d = new StringBuilder("M0 0");
    for (int i = 0; i < 2_000_000; i++) {
      d.append(" L1 1");
    }
    SpriteMarkupReader.Result r = parse("<svg viewBox=\"0 0 10 10\"><path d=\"" + d + "\"/></svg>");
    assertNull(r.sprite());
    assertTrue(r.error().contains("too complex"), r.error());
  }

  @Test
  void moreShapesThanTheBoundIsAnError() {
    StringBuilder svg = new StringBuilder("<svg viewBox=\"0 0 10 10\">");
    for (int i = 0; i <= SpriteMarkupReader.MAX_SHAPES; i++) {
      svg.append("<circle cx=\"1\" cy=\"1\" r=\"1\"/>");
    }
    SpriteMarkupReader.Result r = parse(svg + "</svg>");
    assertNull(r.sprite());
    assertTrue(r.error().contains("too many shapes"), r.error());
  }

  @Test
  void deepNestingIsAnError() {
    StringBuilder svg = new StringBuilder("<svg viewBox=\"0 0 10 10\">");
    for (int i = 0; i < 200; i++) {
      svg.append("<g>");
    }
    SpriteSet.Collected c = collect("sprite $a " + svg + "</svg>");
    assertTrue(c.hasErrors());
    assertTrue(c.issues().get(0).message().contains("nested too deeply"), c.issues().toString());
  }

  @Test
  void aClockPastItsDeadlineIsAnError() {
    SpriteSet.Collected c = SpriteSet.collect(lines("sprite $a " + CIRCLE), "f", Limits.defaults(),
        System.nanoTime() - 1);
    assertTrue(c.hasErrors());
    assertTrue(c.issues().get(0).message().contains("time budget"), c.issues().toString());
  }

  // ---- numbers

  @Test
  void numbersOutOfRangeNeverReachTheOutput() {
    String src = "@startuml\nsprite $n <svg viewBox=\"0 0 10 10\"><path d=\"M1e999 0 L5 5 L1e999 1e999\" stroke=\"#000\""
        + " stroke-width=\"1e999\"/><circle cx=\"1e999\" cy=\"5\" r=\"5\"/><circle cx=\"5\" cy=\"5\" r=\"1e999\"/>"
        + "<path d=\"M0 0 L5 5\" transform=\"scale(1e999)\"/><path d=\"M0 0 L9 9\" fill=\"#123456\"/></svg>\n"
        + "A -> B : <$n>\n@enduml\n";
    RenderResult r = render(src);
    assertEquals(0, errors(r), r.issues().toString());
    String svg = r.images().get(0).svg();
    assertFalse(svg.contains("Infinity") || svg.contains("NaN"), svg);
    assertTrue(svg.contains("#123456"));
  }

  @Test
  void aViewBoxIsFourFiniteNumbersAndNothingElse() {
    assertNull(parse("<svg viewBox=\"0 0 1e999 10\"/>").sprite());
    assertNull(parse("<svg viewBox=\"0 0 10 10 junk\"/>").sprite());
    assertNull(parse("<svg viewBox=\"0 0 10 10 5\"/>").sprite());
    assertNull(parse("<svg viewBox=\"0 0 junk 10\"/>").sprite());
    assertNull(parse("<svg viewBox=\"0 0 99999 10\"/>").sprite(), "over the largest box");
    assertTrue(parse("<svg viewBox=\"0 0 99999 10\"/>").error().contains("too large"));
    // a bad viewBox is ignored, as in svg: width and height size the sprite
    Sprite s = parse("<svg viewBox=\"0 0 10 junk\" width=\"7\" height=\"8\"/>").sprite();
    assertNotNull(s);
    assertEquals(7, s.width());
    assertEquals(8, s.height());
    Sprite c = parse("<svg viewBox=\"0,0,10,12\"/>").sprite();
    assertEquals(12, c.height());
    assertNull(parse("<svg width=\"1e999\" height=\"5\"/>").sprite());
    assertNull(parse("<svg width=\"5 junk\" height=\"5\"/>").sprite());
  }

  // ---- comments and the end of a definition

  @Test
  void aClosingTagInsideACommentDoesNotEndTheDefinition() {
    SpriteSet.Collected c = collect("sprite $a <svg viewBox=\"0 0 10 10\"><!-- </svg>", "still the comment -->",
        "<circle cx=\"5\" cy=\"5\" r=\"5\"/></svg>", "A -> B");
    assertFalse(c.hasErrors(), c.issues().toString());
    assertNotNull(c.set().find("a"));
    assertEquals(1, c.lines().size());
    assertEquals("A -> B", c.lines().get(0).text());
    assertFalse(c.set().find("a").isEmpty());
  }

  @Test
  void anUnclosedCommentSwallowsTheRestAndTheDefinitionIsAnError() {
    SpriteSet.Collected c = collect("sprite $a <svg viewBox=\"0 0 10 10\"><!-- </svg>", "A -> B");
    assertTrue(c.hasErrors());
    assertNull(c.set().find("a"));
  }

  @Test
  void theRootEndTagMayHaveBlanksBeforeItsBracket() {
    SpriteSet.Collected c = collect("sprite $a <svg viewBox=\"0 0 10 10\">", "</svg  >", "A -> B");
    assertFalse(c.hasErrors(), c.issues().toString());
    assertNotNull(c.set().find("a"));
  }

  // ---- time: each scan is linear

  private static void assertFast(String what, Runnable body) {
    long t = System.nanoTime();
    body.run();
    long ms = (System.nanoTime() - t) / 1_000_000;
    assertTrue(ms < SECONDS_10.toMillis(), what + " took " + ms + " ms");
  }

  @Test
  void unclosedCommentsAreReadInLinearTime() {
    assertFast("unclosed comments", () -> {
      String svg = "<svg viewBox=\"0 0 10 10\">" + "<!--x".repeat(40_000) + "</svg>";
      assertNotNull(parse(svg).sprite()); // the first comment runs to the end; the box is known
    });
  }

  @Test
  void anUnclosedMultiLineSvgIsReadInLinearTime() {
    assertFast("unclosed multi-line svg", () -> {
      String[] l = new String[40_001];
      l[0] = "sprite $a <svg viewBox=\"0 0 10 10\">";
      for (int i = 1; i < l.length; i++) {
        l[i] = "<circle cx=\"5\" cy=\"5\" r=\"5\"/>";
      }
      SpriteSet.Collected c = collect(l);
      assertTrue(c.hasErrors());
    });
  }

  @Test
  void aMultiLineSvgWithItsEndNearTheEndIsReadInLinearTime() {
    assertFast("long multi-line svg", () -> {
      String[] l = new String[40_002];
      l[0] = "sprite $a <svg viewBox=\"0 0 10 10\">";
      for (int i = 1; i < l.length - 1; i++) {
        l[i] = "<g>";
      }
      l[l.length - 1] = "</svg>";
      // too deep: an error, quickly
      assertTrue(collect(l).hasErrors());
    });
  }

  @Test
  void aLongRunOfBlanksInADefinitionLineIsReadInLinearTime() {
    assertFast("blanks", () -> {
      SpriteSet.Collected c = collect("sprite $a x" + " ".repeat(40_000) + "y");
      assertFalse(c.hasErrors());
      assertEquals(1, c.lines().size());
    });
  }

  @Test
  void manyUnmatchedClosingTagsAreReadInLinearTime() {
    assertFast("unmatched closings", () -> {
      String svg = "<svg viewBox=\"0 0 10 10\">" + "<g>".repeat(50) + "</x>".repeat(50_000) + "</svg>";
      assertNotNull(parse(svg).sprite());
    });
  }

  @Test
  void manyOpeningTagsFailAtTheNestingBoundNotAfterAQuadraticScan() {
    assertFast("deep open tags", () -> {
      String svg = "<svg viewBox=\"0 0 10 10\">" + "<g>".repeat(50_000) + "</x>".repeat(50_000) + "</svg>";
      SpriteMarkupReader.Result r = SpriteMarkupReader.parse("s", svg,
          new SpriteSet.Budget(System.nanoTime() + 60_000_000_000L, 100, 1_000_000));
      assertNull(r.sprite());
      assertTrue(r.error().contains("nested too deeply"));
    });
  }

  @Test
  void aLongAttributeRunIsReadInLinearTime() {
    assertFast("attribute run", () -> {
      String junk = "a".repeat(200_000);
      assertNotNull(parse("<svg viewBox=\"0 0 10 10\"><path " + junk + " d=\"M0 0 L5 5\"/></svg>").sprite());
      assertNotNull(parse("<svg viewBox=\"0 0 10 10\"><g " + junk + "><path d=\"M0 0 L5 5\"/></g></svg>").sprite());
      assertNull(parse("<svg width=\"1" + " ".repeat(200_000) + "x\" height=\"1\"/>").sprite());
      assertNull(parse("<svg width=\"" + "1".repeat(200_000) + "x\" height=\"1\"/>").sprite());
    });
  }

  @Test
  void aLongScaleOptionIsReadInLinearTime() {
    assertFast("scale option", () -> {
      RenderResult r = render("@startuml\nA -> B : <$s{scale=" + "1".repeat(100_000) + "x}> <&plus*" + "1".repeat(100_000)
          + "x>\n@enduml\n");
      assertNotNull(r);
    });
  }

  @Test
  void aWholeHostileSourceStaysInsideTheLimitsAndTheClock() {
    assertFast("hostile source", () -> {
      StringBuilder b = new StringBuilder("@startuml\n");
      for (int i = 0; i < 20_000; i++) {
        b.append("sprite $a").append(i).append(" <svg viewBox=\"0 0 1 1\"><!--\n");
      }
      RenderResult r = render(b.append("@enduml\n").toString());
      assertTrue(r.images().isEmpty());
    });
  }

  // ---- literal text and scope

  @Test
  void aNoteBodyIsTextNotADefinition() {
    SpriteSet.Collected c = collect("@startuml", "note as N", "sprite $x jar:archimate/nosuch", "sprite $y " + CIRCLE,
        "end note", "sprite $z " + CIRCLE, "@enduml");
    assertFalse(c.hasErrors(), c.issues().toString());
    assertNull(c.set().find("x"));
    assertNull(c.set().find("y"));
    assertNotNull(c.set().find("z"));
    assertEquals(6, c.lines().size()); // everything but the definition outside the note
  }

  @Test
  void legendHeaderTitleAndRefBodiesAreTextToo() {
    for (String open : new String[] {"legend right", "header", "center footer", "title", "caption", "ref over A, B",
        "rnote left of A", "note over A"}) {
      String end = open.contains("ref") ? "end ref" : "end " + open.replaceAll("^(center |right |left )", "")
          .replaceAll(" .*", "");
      SpriteSet.Collected c = collect(open, "sprite $q " + CIRCLE, end);
      assertNull(c.set().find("q"), open);
      assertTrue(c.issues().isEmpty(), open);
    }
  }

  @Test
  void aOneLineNoteDoesNotHideTheDefinitionsAfterIt() {
    SpriteSet.Collected c = collect("note left of A : text", "note \"x\" as N", "sprite $a " + CIRCLE, "end note");
    assertNotNull(c.set().find("a"));
    SpriteSet.Collected d = collect("note over A", "sprite $a " + CIRCLE); // no end: not a body
    assertNotNull(d.set().find("a"));
  }

  @Test
  void aSpriteLineInAClassNoteKeepsTheDiagramAndTheNote() {
    RenderResult r = render("@startuml\nclass A\nnote right of A\nsprite $x jar:archimate/nosuch\nend note\n@enduml\n");
    assertEquals(0, errors(r), r.issues().toString());
    assertEquals(1, r.images().size());
    assertTrue(r.images().get(0).svg().contains("sprite"));
  }

  @Test
  void dataBlocksAreNotScannedForSprites() {
    RenderResult r = render("@startjson\n{\"a\": 1}\n@endjson\n@startyaml\na: b\nsprite $x <svg\n@endyaml\n");
    assertFalse(r.images().isEmpty());
    assertTrue(r.issues().stream().noneMatch(i -> i.message().contains("Syntax Error")), r.issues().toString());
  }

  @Test
  void aSequenceWithPixelAndSvgSpritesDrawsTheSvgSpriteAndWarnsOnce() {
    RenderResult r = render("@startuml\nsprite $px [2x2/16] {\nFF\nFF\n}\nsprite $s " + CIRCLE
        + "\nA -> B : x <$s> y\n@enduml\n");
    assertEquals(1, r.images().size(), r.issues().toString());
    assertTrue(r.images().get(0).svg().contains("#123456"), "the svg sprite is drawn");
    long warnings = r.issues().stream().filter(i -> i.message().contains("Pixel sprites are not supported")).count();
    assertEquals(1, warnings, r.issues().toString());
  }

  @Test
  void aCallersScopeIsKeptByTheSequenceRenderer() {
    SpriteSet set = collect("sprite $s " + CIRCLE).set();
    assertTrue(SpriteSet.within(set, SpriteSet::inScope));
    assertFalse(SpriteSet.inScope());
  }

  // ---- paint and layout details that the review found

  @Test
  void theNamedBlueIsRecolouredButALiteralBlueIsNot() {
    Sprite s = parse("<svg viewBox=\"0 0 10 10\"><path d=\"M0 0 L5 5\" fill=\"#F00\" stroke=\"#F00\"/></svg>").sprite();
    org.hl7.fhir.uml.draw.PathShape named = (org.hl7.fhir.uml.draw.PathShape) s
        .elements(0, 0, 1, org.hl7.fhir.uml.draw.Paint.BLACK, Sprite.colourOption("blue")).get(0);
    org.hl7.fhir.uml.draw.PathShape literal = (org.hl7.fhir.uml.draw.PathShape) s
        .elements(0, 0, 1, org.hl7.fhir.uml.draw.Paint.BLACK, Sprite.colourOption("#0000ff")).get(0);
    assertEquals("#0000FE", named.fill().text());
    assertEquals("#00F", literal.fill().text());
  }

  @Test
  void spriteRunsWrapLikeWords() {
    SpriteSet set = collect("sprite $a <svg viewBox=\"0 0 26 13\"><path d=\"M0 0 L26 13\"/></svg>").set();
    TextMeasurer m = new JdkTextMeasurer();
    TextLayout one = SpriteSet.within(set, () -> TextBlockLayout.layout(CreoleParser.parseLabel("<$a><$a>"), m,
        LayoutOptions.of(FontSpec.of(13), Align.LEFT)));
    TextLayout wrapped = SpriteSet.within(set, () -> TextBlockLayout.layout(CreoleParser.parseLabel("<$a><$a>"), m,
        LayoutOptions.of(FontSpec.of(13), Align.LEFT).withWrapWidth(40)));
    assertEquals(52, one.width(), 1e-9);
    assertEquals(26, wrapped.width(), 1e-9, "each sprite on its own line");
    assertTrue(wrapped.height() > one.height());
  }

  @Test
  void theOrderOfTwoTallSpritesDoesNotChangeTheLineHeights() {
    SpriteSet set = collect("sprite $h16 <svg viewBox=\"0 0 16 16\"><path d=\"M0 0 L5 5\"/></svg>",
        "sprite $h20 <svg viewBox=\"0 0 20 20\"><path d=\"M0 0 L5 5\"/></svg>").set();
    TextMeasurer m = new JdkTextMeasurer();
    FontSpec arial = new FontSpec("SansSerif", 13, false, false);
    double a = SpriteSet.within(set, () -> TextBlockLayout.layout(CreoleParser.parseLabel("<$h16> x <$h20>\nnext"), m,
        LayoutOptions.of(arial, Align.LEFT)).height());
    double b = SpriteSet.within(set, () -> TextBlockLayout.layout(CreoleParser.parseLabel("<$h20> x <$h16>\nnext"), m,
        LayoutOptions.of(arial, Align.LEFT)).height());
    assertEquals(a, b, 1e-9);
  }
}
