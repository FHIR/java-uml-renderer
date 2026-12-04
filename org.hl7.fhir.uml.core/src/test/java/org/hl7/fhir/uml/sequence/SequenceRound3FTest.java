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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.IncludeResolver;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.preproc.Preprocessor;
import org.hl7.fhir.uml.source.BlockSplitter;
import org.junit.jupiter.api.Test;

/** Round 3 behaviours (decision 0070): gap spreading, box spacing, number and kind fonts, group fonts, frames. */
class SequenceRound3FTest {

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

  /** The x of every lifeline (a dashed vertical line), left to right. */
  private static List<Double> lifelines(String svg) {
    List<Double> out = new ArrayList<>();
    Matcher m = Pattern
        .compile("<line x1=\"([-0-9.]+)\" y1=\"[-0-9.]+\" x2=\"\\1\" y2=\"[-0-9.]+\" style=\"[^\"]*dasharray")
        .matcher(svg);
    while (m.find()) {
      out.add(Double.parseDouble(m.group(1)));
    }
    return out;
  }

  /** The x, y and font size of the first text with this content. */
  private static double[] text(String svg, String content) {
    Matcher m = Pattern.compile("<text x=\"([-0-9.]+)\" y=\"([-0-9.]+)\"[^>]*?font-size=\"([-0-9.]+)\"[^>]*>"
        + Pattern.quote(content) + "</text>").matcher(svg);
    assertTrue(m.find(), "no text " + content);
    return new double[] {Double.parseDouble(m.group(1)), Double.parseDouble(m.group(2)),
        Double.parseDouble(m.group(3))};
  }

  private static int count(String s, String part) {
    int n = 0;
    for (int i = s.indexOf(part); i >= 0; i = s.indexOf(part, i + 1)) {
      n++;
    }
    return n;
  }

  @Test
  void theShortfallOfAMessageOverSeveralLifelinesGoesToTheLastGap() {
    String plain = svg("participant A\nparticipant B\nparticipant C\nA -> B : x\nB -> C : x");
    String wide = svg("participant A\nparticipant B\nparticipant C\nA -> C : a very long label over both gaps");
    List<Double> p = lifelines(plain);
    List<Double> w = lifelines(wide);
    assertEquals(p.get(1) - p.get(0), w.get(1) - w.get(0), 0.5, "the first gap keeps its natural width");
    assertTrue(w.get(2) - w.get(1) > p.get(2) - p.get(1) + 50, "the last gap takes the shortfall");
  }

  @Test
  void aMessageWithHeadsAtBothEndsPutsItsLabelSeventeenFromTheLifeline() {
    String both = svg("A o<-[#red]->o B : label");
    String one = svg("A -> B : label");
    assertEquals(17, text(both, "label")[0] - lifelines(both).get(0), 0.01);
    assertEquals(7, text(one, "label")[0] - lifelines(one).get(0), 0.01);
  }

  @Test
  void lineBreaksAtTheEndOfALinkTextAddNoLineToAParticipantHead() {
    String linked = svg("participant \"[[x.html Result\\nRecord\\n]]\" as R\nR -> R : x");
    String plain = svg("participant \"[[x.html Result\\nRecord]]\" as R\nR -> R : x");
    Matcher a = Pattern.compile(" height=\"([0-9]+)px\"").matcher(linked);
    Matcher b = Pattern.compile(" height=\"([0-9]+)px\"").matcher(plain);
    assertTrue(a.find() && b.find());
    assertEquals(b.group(1), a.group(1));
  }

  @Test
  void theAutonumberTakesTheMessageFont() {
    String s = svg("skinparam ArrowFontSize 20\nautonumber\nA -> B : hello");
    assertEquals(20, text(s, "1")[2], 0.001);
  }

  @Test
  void aControlNameIgnoresTheParticipantFontSize() {
    String s = svg("skinparam ParticipantFontSize 20\ncontrol C\nparticipant P\nC -> P : x");
    assertEquals(14, text(s, "C")[2], 0.001);
    assertEquals(20, text(s, "P")[2], 0.001);
  }

  @Test
  void aControlNameFollowsItsOwnFontSize() {
    String s = svg("skinparam ControlFontSize 18\ncontrol C\nC -> C : x");
    assertEquals(18, text(s, "C")[2], 0.001);
  }

  @Test
  void theGroupFontSizeSetsTheSecondaryLabelAndLeavesTheTab() {
    String s = svg("skinparam sequenceGroupFontSize 15\nA -> B : x\nalt cond\nB -> A : y\nend");
    assertEquals(13, text(s, "alt")[2], 0.001);
    assertEquals(15, text(s, "[cond]")[2], 0.001);
  }

  @Test
  void wordWrappedLabelsWriteTheSpacesAroundBoldTextAsTexts() {
    String s = svg("skinparam maxMessageSize 300\nA -> B : GET **ANY** Resource");
    assertEquals(1, count(s, ">GET<"));
    assertEquals(1, count(s, ">ANY<"));
    assertEquals(2, count(s, ">\u00A0</text>"));
  }

  @Test
  void aFrameAroundANoteOverAParticipantReachesTwentyOnePastTheNote() {
    String s = svg("A -> B : x\ngroup g\nnote over A : some note text\nA -> B : y\nend");
    Matcher n = Pattern.compile("<path d=\"([^\"]*)\"[^>]*#FEFFDD").matcher(s);
    assertTrue(n.find(), s);
    double noteRight = 0;
    Matcher xs = Pattern.compile("L([-0-9.]+),").matcher(n.group(1));
    while (xs.find()) {
      noteRight = Math.max(noteRight, Double.parseDouble(xs.group(1)));
    }
    Matcher f = Pattern.compile("<rect x=\"([-0-9.]+)\" y=\"[-0-9.]+\" width=\"([-0-9.]+)\"[^>]*fill=\"none\"")
        .matcher(s);
    assertTrue(f.find());
    assertEquals(21, Double.parseDouble(f.group(1)) + Double.parseDouble(f.group(2)) - noteRight, 1.0);
  }

  @Test
  void aSpanningMessageDoesNotCountTheBoxPaddingTwice() {
    String boxed = svg("box \"One\"\nparticipant A\nend box\nbox \"Two\"\nparticipant B\nparticipant C\nend box\n"
        + "A -> C : a label that is long enough to need both gaps\nB -> C : x");
    String flat = svg("participant A\nparticipant B\nparticipant C\nA -> C : a label that is long enough to need"
        + " both gaps\nB -> C : x");
    double boxedSpan = lifelines(boxed).get(2) - lifelines(boxed).get(0);
    double flatSpan = lifelines(flat).get(2) - lifelines(flat).get(0);
    assertTrue(boxedSpan >= flatSpan, "the box padding is never lost");
    assertTrue(boxedSpan < flatSpan + 40, "and is not counted twice: " + boxedSpan + " vs " + flatSpan);
  }

  @Test
  void aRefOverTwoParticipantsRunsFromTwoInsideTheLeftHeadToTwoInsideTheRightHead() {
    String s = svg("actor Alice\nparticipant \"A rather long participant name\" as B\nAlice -> B : x\n"
        + "ref over Alice, B : see elsewhere");
    List<Double> x = lifelines(s);
    Matcher h = Pattern.compile("<rect x=\"([-0-9.]+)\" y=\"[-0-9.]+\" width=\"([-0-9.]+)\"[^>]*fill=\"#E2E2F0\"")
        .matcher(s);
    assertTrue(h.find());
    double bRight = Double.parseDouble(h.group(1)) + Double.parseDouble(h.group(2));
    Matcher f = Pattern.compile("<rect x=\"([-0-9.]+)\" y=\"[-0-9.]+\" width=\"([-0-9.]+)\"[^>]*fill=\"none\"")
        .matcher(s);
    assertTrue(f.find());
    assertEquals(bRight - 2, Double.parseDouble(f.group(1)) + Double.parseDouble(f.group(2)), 0.01);
    assertTrue(Double.parseDouble(f.group(1)) < x.get(0) - 10, "the left end reaches over the actor's name");
  }

  @Test
  void anEmptyLineInANoteIsDrawnAsANonBreakingSpace() {
    String s = svg("A -> B : x\nnote right of B\nfirst line\n\n  second line\nend note");
    assertEquals(1, count(s, "\u00a0</text>"));
  }

  @Test
  void aStarDirectlyBeforeTextIsABulletButDoubleStarsStayBold() {
    String s = svg("A -> B : x\nnote right of B\n*first item\n**bold** text\nend note");
    assertTrue(s.contains(">first item</text>"), "the star is not part of the text");
    assertTrue(s.contains("<ellipse"), "a bullet is drawn");
    assertTrue(s.contains("font-weight=\"700\""), "double stars still make bold text");
  }

  @Test
  void theMotivationColourFillsANote() {
    String s = svg("A -> B : x\nrnote right of B #motivation\ntext\nend note");
    assertTrue(s.toUpperCase().contains("#CCF"), s);
  }
}
