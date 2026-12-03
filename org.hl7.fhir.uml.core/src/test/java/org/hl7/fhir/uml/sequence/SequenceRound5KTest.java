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

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.IncludeResolver;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.preproc.Preprocessor;
import org.hl7.fhir.uml.source.BlockSplitter;
import org.junit.jupiter.api.Test;

/** Geometry of burn-down round 5, lane K (decision 0120). */
class SequenceRound5KTest {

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

  /** Left and right x of the first note body path. */
  private static double[] notePath(String svg) {
    Matcher m = Pattern.compile("<path d=\"M([-0-9.]+),[-0-9.]+ L[-0-9.]+,[-0-9.]+ L([-0-9.]+),").matcher(svg);
    assertTrue(m.find(), "note path");
    return new double[] {Double.parseDouble(m.group(1)), Double.parseDouble(m.group(2))};
  }

  @Test
  void noteOverTwoFarApartParticipantsSpansTheHeadsLessTen() {
    String s = svg("participant \"A fairly long head name\" as A\nparticipant \"Another quite long head\" as B\n"
        + "A -> B : a pretty wide label on the arrow that keeps them apart\nnote over A, B : short");
    double[] n = notePath(s);
    assertTrue(n[0] < 20, "starts near the left head: " + n[0]);
    assertTrue(n[1] - n[0] > 200, "much wider than its text: " + (n[1] - n[0]));
  }

  @Test
  void noteOverTwoParticipantsWiderThanTheSpanKeepsTheTextWidth() {
    String s = svg("A -> B : x\nnote over A, B : a note whose text is wider than the span between them");
    double[] n = notePath(s);
    assertTrue(n[1] - n[0] < 400);
  }

  private static double firstLifeline(String svg) {
    Matcher m = Pattern.compile("<line x1=\"([-0-9.]+)\"[^>]*stroke-dasharray").matcher(svg);
    assertTrue(m.find(), "lifeline");
    return Double.parseDouble(m.group(1));
  }

  @Test
  void createdParticipantWithAliasHasItsHeadAtTheMessage() {
    String s = svg("participant S\nparticipant C\nC -> S : x\ncreate Endpoint as E\nC -> E : Create");
    // the head sits at the message row (second head text), not at the top
    Matcher m = Pattern.compile("<text x=\"[-0-9.]+\" y=\"([-0-9.]+)\"[^>]*>Endpoint</text>").matcher(s);
    assertTrue(m.find());
    assertTrue(Double.parseDouble(m.group(1)) > 60, "head below the first message: " + m.group(1));
  }

  @Test
  void boxPaddingMovesTheFirstBoxAndWidensTheGapBetweenBoxes() {
    String plain = svg("box \"b\"\nparticipant A\nend box\nbox \"c\"\nparticipant B\nend box\nA -> B : x");
    String padded = svg("skinparam boxPadding 20\nbox \"b\"\nparticipant A\nend box\nbox \"c\"\nparticipant B\nend box\nA -> B : x");
    assertEquals(20, firstLifeline(padded) - firstLifeline(plain), 0.01);
    Matcher a = Pattern.compile("<line x1=\"([-0-9.]+)\"[^>]*stroke-dasharray").matcher(plain);
    Matcher b = Pattern.compile("<line x1=\"([-0-9.]+)\"[^>]*stroke-dasharray").matcher(padded);
    java.util.List<Double> pa = new java.util.ArrayList<>();
    java.util.List<Double> pb = new java.util.ArrayList<>();
    while (a.find()) {
      pa.add(Double.parseDouble(a.group(1)));
    }
    while (b.find()) {
      pb.add(Double.parseDouble(b.group(1)));
    }
    double gapPlain = pa.stream().distinct().sorted().toList().get(1) - pa.stream().distinct().sorted().toList().get(0);
    double gapPadded = pb.stream().distinct().sorted().toList().get(1) - pb.stream().distinct().sorted().toList().get(0);
    assertEquals(40, gapPadded - gapPlain, 0.01);
  }

  @Test
  void blankLineAfterTableRowsInANoteIsStillALine() {
    String s = svg("A -> B : x\nnote left of B\n|_ a\n|_ b\n\nplain\nend note");
    assertTrue(s.contains("\u00a0"), "the blank line is a non-breaking space text");
  }

  @Test
  void noteLeftOfSecondLifelineMovesTheFirstOneToo() {
    String s = svg("A -> B : x\nnote left of B : a rather long note text that needs room on the left side");
    // the first lifeline moves right with the second instead of staying at the margin
    assertTrue(firstLifeline(s) > 60, "first lifeline: " + firstLifeline(s));
  }

  @Test
  void linkedLineAmongPlainLinesInAHeadIsCentred() {
    String s = svg("participant \"[[a.html Holder]]\\n(as a much longer line)\" as H\nH -> H : x");
    Matcher m = Pattern.compile("<text x=\"([-0-9.]+)\"[^>]*>Holder</text>").matcher(s);
    assertTrue(m.find());
    assertTrue(Double.parseDouble(m.group(1)) > 25, "centred, not at the left edge: " + m.group(1));
  }

  private static double secondLifeline(String svg) {
    Matcher m = Pattern.compile("<line x1=\"([-0-9.]+)\"[^>]*stroke-dasharray").matcher(svg);
    java.util.TreeSet<Double> xs = new java.util.TreeSet<>();
    while (m.find()) {
      xs.add(Double.parseDouble(m.group(1)));
    }
    return xs.higher(xs.first());
  }

  @Test
  void leftNoteAfterAFrameEndingSelfMessageLiftsTheFrameClearance() {
    String plain = svg("participant A\nparticipant B\ngroup g\nA -> A : a self message label\nend\nA -> B : x");
    String noted = svg("participant A\nparticipant B\ngroup g\nA -> A : a self message label\nnote left : n\nend\nA -> B : x");
    assertTrue(secondLifeline(plain) - firstLifeline(plain) > secondLifeline(noted) - firstLifeline(noted) + 10,
        "the frame clearance applies without the note only");
  }

  @Test
  void numberedDottedRuleLabelKeepsItsTextWhereAPlainLabelWould() {
    String ruled = svg("autonumber\nA -> B : ..some text..");
    String plain = svg("autonumber\nA -> B : some text");
    Pattern p = Pattern.compile("<text x=\"([-0-9.]+)\"[^>]*>some text</text>");
    Matcher a = p.matcher(ruled);
    Matcher b = p.matcher(plain);
    assertTrue(a.find() && b.find());
    assertEquals(Double.parseDouble(b.group(1)), Double.parseDouble(a.group(1)), 0.01);
  }
}
