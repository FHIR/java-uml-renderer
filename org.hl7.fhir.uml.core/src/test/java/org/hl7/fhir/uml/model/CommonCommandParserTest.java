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
package org.hl7.fhir.uml.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.hl7.fhir.uml.draw.Anchor;
import org.hl7.fhir.uml.draw.Element;
import org.hl7.fhir.uml.draw.Line;
import org.hl7.fhir.uml.draw.Paint;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.draw.PathShape;
import org.hl7.fhir.uml.draw.Rect;
import org.hl7.fhir.uml.draw.Stroke;
import org.hl7.fhir.uml.draw.TextRun;
import org.hl7.fhir.uml.draw.DisplayTransform;
import org.hl7.fhir.uml.model.CommonCommandParser;
import org.hl7.fhir.uml.model.CommonCommands;
import org.hl7.fhir.uml.model.CommonCommands.HAlign;
import org.hl7.fhir.uml.model.CommonCommands.VAlign;
import org.hl7.fhir.uml.model.ScaleSpec;
import org.junit.jupiter.api.Test;

class CommonCommandParserTest {

  private static CommonCommandParser feed(String... lines) {
    CommonCommandParser p = new CommonCommandParser();
    for (int i = 0; i < lines.length; i++) {
      p.accept(i + 1, lines[i]);
    }
    p.finish();
    return p;
  }

  @Test
  void hideAndShowLastWins() {
    CommonCommands c = feed("hide footbox", "hide  Empty   Members", "show footbox").build();
    assertFalse(c.isHidden("footbox"));
    assertTrue(c.isExplicitlyShown("footbox"));
    assertTrue(c.isHidden("empty members"));
    assertFalse(c.isHidden("circle"));
  }

  @Test
  void keywordsAreCaseInsensitiveAndOtherLinesAreNotConsumed() {
    CommonCommandParser p = new CommonCommandParser();
    assertTrue(p.accept(1, "TITLE Shout"));
    assertTrue(p.accept(2, "  Footer   x  "));
    assertFalse(p.accept(3, "Alice -> Bob : title"));
    assertFalse(p.accept(4, "titles are not commands"));
    assertEquals("Shout", p.build().title().text());
    assertEquals("x", p.build().footer().text());
    assertEquals(1, p.build().title().sourceLine());
  }

  @Test
  void blocksConsumeEveryLineUntilTheEnd() {
    CommonCommandParser p = new CommonCommandParser();
    assertTrue(p.accept(1, "legend top right"));
    assertTrue(p.accept(2, ""));
    assertTrue(p.accept(3, "  title looks like a command"));
    assertTrue(p.accept(4, " second"));
    assertTrue(p.accept(5, "endlegend"));
    assertFalse(p.accept(6, "A -> B"));
    CommonCommands c = p.build();
    // a legend keeps its indentation relative to its least indented line (decision 0322)
    assertEquals(" title looks like a command\nsecond", c.legend().text());
    assertEquals(VAlign.TOP, c.legend().vertical());
    assertEquals(HAlign.RIGHT, c.legend().horizontal());
    assertNull(c.title());
  }

  @Test
  void unterminatedBlockWarnsAndKeepsText() {
    CommonCommandParser p = feed("title", " Half");
    assertEquals("Half", p.build().title().text());
    assertEquals(1, p.warnings().size());
    assertEquals(1, p.warnings().get(0).line());
  }

  @Test
  void laterStatementsReplaceEarlierOnes() {
    CommonCommands c = feed("header one", "right header two").build();
    assertEquals("two", c.header().text());
    assertEquals(HAlign.RIGHT, c.header().align());
  }

  @Test
  void scaleForms() {
    assertEquals(new ScaleSpec(ScaleSpec.Kind.FACTOR, false, 0.5, 0),
        feed("scale 0.5").build().scale());
    assertEquals(new ScaleSpec(ScaleSpec.Kind.BOX, false, 300, 500),
        feed("scale 300x500").build().scale());
    assertEquals(new ScaleSpec(ScaleSpec.Kind.HEIGHT, true, 400, 0),
        feed("scale max 400 height").build().scale());
    assertEquals(new ScaleSpec(ScaleSpec.Kind.FACTOR, false, 2.0 / 3, 0),
        feed("scale 2/3").build().scale()); // a ratio is its quotient (corpus journeymap)
    assertEquals(new ScaleSpec(ScaleSpec.Kind.FACTOR, true, 0.5, 0), feed("scale max 1 / 2").build().scale());
    CommonCommandParser bad = feed("scale 0", "scale 1/0");
    assertNull(bad.build().scale());
    assertEquals(2, bad.warnings().size());
  }

  @Test
  void scaleFactorsAreSane() {
    assertTrue(new ScaleSpec(ScaleSpec.Kind.FACTOR, false, 1e300, 0).factor(100, 100) * 100
        <= ScaleSpec.MAX_SIDE + 1e-6);
    double f = new ScaleSpec(ScaleSpec.Kind.FACTOR, false, 1e9, 0).factor(100, 50);
    assertTrue(f * 100 <= ScaleSpec.MAX_SIDE + 1e-6);
    assertEquals(1, new ScaleSpec(ScaleSpec.Kind.WIDTH, false, 10, 0).factor(0, 0));
  }

  @Test
  void everyScaleFormIsCappedAtFour() {
    // spec scale.md 2: scale 5, scale 8/2, scale 1000 width and scale 600*600 all stop at 4 (COM-09 *-plain-5 ..)
    assertEquals(4, new ScaleSpec(ScaleSpec.Kind.FACTOR, false, 5, 0).factor(100, 100));
    assertEquals(4, feed("scale 8/2").build().scale().factor(100, 100));
    assertEquals(3.99, new ScaleSpec(ScaleSpec.Kind.FACTOR, false, 3.99, 0).factor(100, 100));
    assertEquals(4, new ScaleSpec(ScaleSpec.Kind.WIDTH, false, 1000, 0).factor(119, 163));
    assertEquals(1, new ScaleSpec(ScaleSpec.Kind.FACTOR, true, 5, 0).factor(100, 100));
  }

  @Test
  void aScaleStatementIsOneOfTheFormsOrNone() {
    for (String ok : List.of("scale 2", "scale .5", "scale 3/2", "scale 100 width", "SCALE MAX 100  Width",
        "scale 300*500", "scale 300 x 500", "scale 0 width")) {
      assertTrue(CommonCommandParser.isScaleStatement(ok), ok);
    }
    // COM-10 err-*: the oracle rejects the whole block for these
    for (String bad : List.of("scale 100 width x", "scale 100width", "scale 1e2", "scale -3", "scale abc", "scale")) {
      assertTrue(!CommonCommandParser.isScaleStatement(bad), bad);
    }
  }

  @Test
  void transformScalesEverythingTheOracleScales() {
    PathData path = new PathData().moveTo(1, 2).arcTo(3, 4, 0, false, true, 5, 6);
    List<Element> in = List.of(
        Rect.rounded(10, 20, 30, 40, 2, 2, Paint.WHITE, Stroke.dashed(Paint.BLACK, 1, 5, 5)),
        new Line(0, 0, 10, 10, Stroke.of(Paint.BLACK, 0.5)),
        new PathShape(path, Paint.NONE, Stroke.of(Paint.BLACK, 1)),
        new TextRun(4, 8, "ab", null, 14, Paint.BLACK, false, false,
            org.hl7.fhir.uml.draw.Decoration.NONE, 20));
    List<Element> out = DisplayTransform.scale(in, 0.5);
    Rect r = (Rect) out.get(0);
    assertEquals(5, r.x());
    assertEquals(20, r.height());
    assertEquals(1, r.rx());
    assertEquals(0.5, r.stroke().width());
    assertEquals(2.5, r.stroke().dash()[0]);
    assertEquals(0.25, ((Line) out.get(1)).stroke().width());
    PathData.Command arc = ((PathShape) out.get(2)).data().commands().get(1);
    assertEquals(1.5, arc.args()[0]);
    assertEquals(2.5, arc.args()[5]);
    TextRun t = (TextRun) out.get(3);
    assertEquals(7, t.fontSize());
    assertEquals(10, t.textLength());
    List<Element> moved = DisplayTransform.translate(in, 1, 2);
    assertEquals(11, ((Rect) moved.get(0)).x());
    assertEquals(6, ((PathShape) moved.get(2)).data().commands().get(1).args()[5]);
    assertEquals(Anchor.class, new Anchor("a", "t", "_top", List.of()).getClass());
  }

  // ---- quoted page furniture (class.md 15.6, TXT-19)

  @Test
  void unquoteTextDropsOneWholePairOfQuotes() {
    assertEquals("Head Q", CommonCommandParser.unquoteText("\"Head Q\""));
    assertEquals("plain", CommonCommandParser.unquoteText("plain"));
    // an unclosed quote, an inner quote and a lone quote stay
    assertEquals("\"Head Q", CommonCommandParser.unquoteText("\"Head Q"));
    assertEquals("Head Q\"", CommonCommandParser.unquoteText("Head Q\""));
    assertEquals("\"a\" and \"b\"", CommonCommandParser.unquoteText("\"a\" and \"b\""));
    assertEquals("\"", CommonCommandParser.unquoteText("\""));
    assertEquals("", CommonCommandParser.unquoteText("\"\""));
    // a doubled pair is not "one pair round the whole text": it stays
    assertEquals("\"\"x\"\"", CommonCommandParser.unquoteText("\"\"x\"\""));
  }

  @Test
  void headerFooterCaptionAndTitleDropTheirQuotes() {
    CommonCommands c = feed("header \"Head Q\"", "footer \"Foot Q\"", "caption \"Cap Q\"", "title \"Title Q\"")
        .build();
    assertEquals("Head Q", c.header().text());
    assertEquals("Foot Q", c.footer().text());
    assertEquals("Cap Q", c.caption().text());
    assertEquals("Title Q", c.title().text());
    // two statements whose quotes pair across the lines stay as they are
    CommonCommands partial = feed("header \"Head Q", "footer Foot Q\"").build();
    assertEquals("\"Head Q", partial.header().text());
    assertEquals("Foot Q\"", partial.footer().text());
  }

  @Test
  void scaleStatementProblemsFollowTheOracle() {
    // spec scale.md 11 / errors.md 10: syntax errors and zero are errors, "scale -3" is the link scale - 3
    assertEquals("Syntax Error?", CommonCommandParser.scaleProblem("scale"));
    assertEquals("Syntax Error?", CommonCommandParser.scaleProblem("scale abc"));
    assertEquals("Syntax Error?", CommonCommandParser.scaleProblem("scale 2 x"));
    assertEquals("Use a nonzero scale factor", CommonCommandParser.scaleProblem("scale 0"));
    assertEquals(null, CommonCommandParser.scaleProblem("scale 0 width"));
    assertEquals(null, CommonCommandParser.scaleProblem("scale 1 width"));
    assertEquals(null, CommonCommandParser.scaleProblem("scale 2"));
    assertEquals(null, CommonCommandParser.scaleProblem("scale -3"));
    assertTrue(CommonCommandParser.isScaleLink("scale -3"));
    assertTrue(CommonCommandParser.isScaleLink("scale - 3"));
    assertFalse(CommonCommandParser.isScaleLink("scale 3"));
    assertFalse(CommonCommandParser.isScaleLink("scale"));
  }
}
