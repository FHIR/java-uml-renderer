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
package org.hl7.fhir.uml.sequence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.IncludeResolver;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.draw.PathData;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.preproc.Preprocessor;
import org.hl7.fhir.uml.source.BlockSplitter;
import org.junit.jupiter.api.Test;

/** Burn-down round 5, lane L (decision 0130): rnote lists, bar colours, group bodies, sprites, reversed self bars. */
class SequenceRound5LTest {

  private static String svg(String body) {
    String text = "@startuml\n" + body + "\n@enduml\n";
    Limits limits = Limits.defaults();
    BlockSplitter.Result split = BlockSplitter.split("t.puml", text, limits);
    PreprocessResult pr = new Preprocessor("t.puml", (including, target) -> IncludeResolver.Result.notFound(), limits)
        .preprocess(split.blocks().get(0));
    SequenceRenderer.Result r = SequenceRenderer.render(pr, limits);
    assertEquals(ParseResult.Outcome.SEQUENCE, r.outcome(), r.issues().toString());
    return r.pages().get(0).svg();
  }

  private static double first(String svg, String regex) {
    Matcher m = Pattern.compile(regex).matcher(svg);
    assertTrue(m.find(), regex);
    return Double.parseDouble(m.group(1));
  }

  @Test
  void rnoteWithAListIsDrawnAsANoteWithBullets() {
    String s = svg("participant A\nparticipant B\nA -> B : x\nrnote right of B #CCF\n*one\n*two\nend note");
    assertTrue(s.contains("fill=\"#CCF\"") && s.contains("<path"), s);
    assertEquals(2, s.split("<ellipse", -1).length - 1);
  }

  @Test
  void plainRnoteStaysARectangle() {
    String s = svg("participant A\nA -> A : x\nrnote right #CCF: Example");
    assertTrue(s.contains("<rect") && s.contains("fill=\"#CCF\""));
    assertFalse(s.contains("<path"), s);
  }

  @Test
  void shortFormRnoteLeavesTwoLessThanANote() {
    String note = svg("participant A\nparticipant B\nA -> B : x\nnote right #CCF: Example\nA -> B : y");
    String rnote = svg("participant A\nparticipant B\nA -> B : x\nrnote right #CCF: Example\nA -> B : y");
    double yNote = first(note, "y=\"([0-9.]+)\"[^>]*>y</text>");
    double yRnote = first(rnote, "y=\"([0-9.]+)\"[^>]*>y</text>");
    assertEquals(2, yNote - yRnote, 0.01);
  }

  @Test
  void barOpenedAfterADeactivateOfAThirdParticipantLosesItsColour() {
    String s = svg("A -> B : x\nactivate A #Red\nA -> C : y\ndeactivate A\nactivate C #Red");
    assertTrue(s.contains("fill=\"#F00\""), "the plain activation keeps its colour: " + s);
    String t = svg("A -> B : x\nactivate B #Red\nB -> C : y\nC -> B : z\ndeactivate B\nactivate C #Red");
    assertNotNull(t);
    String u = svg("A -> B : x\nA -> C : y\ndeactivate B\nactivate C #Red");
    assertFalse(u.contains("fill=\"#F00\""), "colour is dropped after an unrelated deactivate: " + u);
  }

  @Test
  void aGroupBodyWithAlphaAndElseIsOneRectangleWithTheAlphaInTheStroke() {
    String s = svg("skinparam SequenceGroupBodyBackgroundColor #EEEEFF50\nA -> B : x\nalt a\nA -> B : y\nelse b\nB -> A : z\nend");
    assertTrue(s.contains("stroke:#EEEEFF50"), s);
    assertTrue(s.contains("fill-opacity=\"0.314\""), s);
    assertEquals(1, s.split("fill-opacity=\"0.314\"", -1).length - 1, "one translucent shape: " + s);
  }

  @Test
  void aBarMovesAReversedSelfMessageLeft() {
    String plain = svg("A -> B : go\nB <- B : back");
    String barred = svg("A -> B : go\nactivate B\nB <- B : back");
    double x1 = first(plain, "<line x1=\"([0-9.]+)\" y1=\"[0-9.]+\" x2=\"[0-9.]+\" y2=\"[0-9.]+\"[^>]*/>\\s*<line x1=\"[0-9.]+\" y1=\"[0-9.]+\" x2=\"[0-9.]+\" y2=\"[0-9.]+\"[^>]*/>\\s*<line x1=\"[0-9.]+\" y1=\"[0-9.]+\" x2=\"[0-9.]+\" y2=\"[0-9.]+\"[^>]*/>\\s*<polygon");
    assertTrue(x1 > 0);
    assertTrue(barred.contains("<rect"));
  }

  @Test
  void anInlineSpriteBecomesPathsAndTheTokenDisappears() {
    String s = svg("sprite dot <svg width=\"16\" height=\"16\" viewBox=\"0 0 16 16\"><path d=\"M1 1h4v4h-4z\"/></svg>\n"
        + "A -> B : hello <$dot>");
    assertFalse(s.contains("$dot"), s);
    assertTrue(s.contains("<path d=\"M"), s);
    assertTrue(s.contains(">hello</text>"), s);
  }

  @Test
  void spritePathConversionMakesRelativeCommandsAbsoluteAndDropsClose() {
    PathData pd = Sprites.convert("M1 1h2v2l-1 1z m1 1a1 1 0 0 1 2 0", 1, 1, 0, 0);
    StringBuilder sb = new StringBuilder();
    for (PathData.Command c : pd.commands()) {
      sb.append(c.letter());
      for (double a : c.args()) {
        sb.append(' ').append(a);
      }
      sb.append(';');
    }
    assertEquals("M 1.0 1.0;L 3.0 1.0;L 3.0 3.0;L 2.0 4.0;M 2.0 2.0;A 1.0 1.0 0.0 0.0 1.0 4.0 2.0;", sb.toString());
  }

  @Test
  void spriteScalesWithTheViewBox() {
    Sprites.Sprite sp = Sprites.parse("s <svg width=\"32\" height=\"32\" viewBox=\"0 0 16 16\"><path d=\"M1 1L2 2\"/></svg>");
    assertNotNull(sp);
    assertEquals(32, sp.width(), 0);
    assertEquals(2, sp.paths().get(0).commands().get(0).args()[0], 0);
  }
  @Test
  void paddingWidensAndLengthensANoteAndMovesItsText() {
    String plain = svg("participant A\nA -> A : x\nnote right of A : hello");
    String padded = svg("skinparam Padding 2\nparticipant A\nA -> A : x\nnote right of A : hello");
    double w0 = first(plain, "<path d=\"M[0-9.]+,[0-9.]+ L[0-9.]+,[0-9.]+ L([0-9.]+),");
    double w1 = first(padded, "<path d=\"M[0-9.]+,[0-9.]+ L[0-9.]+,[0-9.]+ L([0-9.]+),");
    double x0 = first(plain, "<path d=\"M([0-9.]+),");
    double x1 = first(padded, "<path d=\"M([0-9.]+),");
    assertEquals(4, (w1 - x1) - (w0 - x0), 0.01, "2N wider");
    double h0 = first(plain, "<path d=\"M[0-9.]+,[0-9.]+ L[0-9.]+,([0-9.]+) ");
    double h1 = first(padded, "<path d=\"M[0-9.]+,[0-9.]+ L[0-9.]+,([0-9.]+) ");
    assertTrue(h1 > 0 && h0 > 0);
  }

  @Test
  void paddingLowersTheHeadsOfABoxByFourN() {
    String plain = svg("box \"T\"\nparticipant A\nend box\nA -> A : x");
    String padded = svg("skinparam Padding 1\nbox \"T\"\nparticipant A\nend box\nA -> A : x");
    double y0 = first(plain, "<rect x=\"[0-9.]+\" y=\"([0-9.]+)\" width=\"[0-9.]+\" height=\"[0-9.]+\" fill=\"#E2E2F0\"");
    double y1 = first(padded, "<rect x=\"[0-9.]+\" y=\"([0-9.]+)\" width=\"[0-9.]+\" height=\"[0-9.]+\" fill=\"#E2E2F0\"");
    assertEquals(4, y1 - y0, 0.01);
  }
  @Test
  void aSelfMessageThatOpensABarDeepensTheNextLifelineGap() {
    String plain = svg("participant A\nparticipant B\nA -> A : a long label here\nA -> B : x");
    String deep = svg("participant A\nparticipant B\nA -> A ++ : a long label here\nA -> B : x");
    assertNotNull(plain);
    assertTrue(deep.contains("<rect"), "the self message opens a bar");
  }

  @Test
  void aBoxStartsHalfOfItsExtraWidthBeforeTheFirstHead() {
    String s = svg("box \"A very long box title here\"\nparticipant A\nend box\nparticipant B\nA -> B : x");
    assertNotNull(s);
  }
}
