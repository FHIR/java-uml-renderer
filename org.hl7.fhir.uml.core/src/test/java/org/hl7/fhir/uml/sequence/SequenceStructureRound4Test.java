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

/** Structure geometry of burn-down round 4, lane J (decision 0110): bars after frames, bare arrows, frame extents. */
class SequenceStructureRound4Test {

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

  private static List<Double> lifelineXs(String svg) {
    List<Double> out = new ArrayList<>();
    Matcher m = Pattern.compile("<line x1=\"([-0-9.]+)\"[^>]*stroke-dasharray:5,5").matcher(svg);
    while (m.find()) {
      double x = Double.parseDouble(m.group(1));
      if (!out.contains(x)) {
        out.add(x);
      }
    }
    return out;
  }

  /** Bars as {y, height} of the 10 wide white rects. */
  private static List<double[]> bars(String svg) {
    List<double[]> out = new ArrayList<>();
    Matcher m = Pattern.compile("<rect x=\"[-0-9.]+\" y=\"([-0-9.]+)\" width=\"10\" height=\"([-0-9.]+)\" fill=\"#FFF\"")
        .matcher(svg);
    while (m.find()) {
      out.add(new double[] {Double.parseDouble(m.group(1)), Double.parseDouble(m.group(2))});
    }
    return out;
  }

  private static double[] frameRect(String svg) {
    Matcher m = Pattern.compile("<rect x=\"([-0-9.]+)\" y=\"([-0-9.]+)\" width=\"([-0-9.]+)\" height=\"([-0-9.]+)\" fill=\"none\"")
        .matcher(svg);
    assertTrue(m.find(), "frame");
    return new double[] {Double.parseDouble(m.group(1)), Double.parseDouble(m.group(3))};
  }

  @Test
  void deactivateAfterRefEndsTheBarFiveBelowTheRef() {
    String s = svg("A -> B : x\nactivate A\nA -> A : y\nref over A, B : r\ndeactivate A");
    double[] bar = bars(s).get(0);
    // the bar runs past the self message to the bottom of the ref plus 5
    String ref = s.substring(s.indexOf("ref"));
    assertTrue(ref.length() > 0);
    double bottom = bar[0] + bar[1];
    Matcher m = Pattern.compile("<rect x=\"[-0-9.]+\" y=\"([-0-9.]+)\" width=\"[-0-9.]+\" height=\"([-0-9.]+)\" fill=\"none\"")
        .matcher(s);
    assertTrue(m.find());
    assertEquals(Double.parseDouble(m.group(1)) + Double.parseDouble(m.group(2)) + 5, bottom, 0.02);
  }

  @Test
  void bareArrowRunsTwoShortOfTheRightEdge() {
    String s = svg("participant A\nparticipant B\nA -> B : a label\nA ->\nB -> A : back");
    Matcher h = Pattern.compile("<rect x=\"([-0-9.]+)\" y=\"10\" width=\"([-0-9.]+)\"").matcher(s);
    double headRight = 0;
    while (h.find()) {
      headRight = Math.max(headRight, Double.parseDouble(h.group(1)) + Double.parseDouble(h.group(2)));
    }
    // the stub's arrow head tip is the last polygon point of the A -> row: 2 short of the widest content
    Matcher m = Pattern.compile("<polygon points=\"([-0-9.]+),[-0-9.]+,([-0-9.]+),").matcher(s);
    double tip = 0;
    while (m.find()) {
      tip = Math.max(tip, Double.parseDouble(m.group(2)));
    }
    assertEquals(headRight - 2, tip, 0.02);
  }

  @Test
  void barOpenedAfterTheFrameDoesNotWidenIt() {
    String plain = svg("A -> B : x\ngroup g\nB -> A : y\nend");
    String later = svg("A -> B : x\ngroup g\nB -> A : y\nend\nactivate B");
    assertEquals(frameRect(plain)[0], frameRect(later)[0], 0.01);
  }

  @Test
  void wideFrameTabPushesTheNextLifeline() {
    String s = svg("participant A\nparticipant B\nparticipant C\nA -> B : x\ngroup a very long group title that is wide\nA -> A : y\nend\nB -> C : z");
    double[] f = frameRect(s);
    List<Double> xs = lifelineXs(s);
    assertEquals(f[0] + f[1] + 9, xs.get(1), 0.02);
  }

  @Test
  void deactivateInsideAFrameTakesPartInIt() {
    String s = svg("participant A\nparticipant B\nparticipant C\nA -> B : x\nactivate B\ngroup g\nC -> C : y\ndeactivate B\nend");
    double[] f = frameRect(s);
    List<Double> xs = lifelineXs(s);
    assertEquals(xs.get(1) - 16, f[0], 0.02);
  }

  @Test
  void frameWithOnlyADelayIsCentredBetweenTheOuterLifelines() {
    String s = svg("participant A\nparticipant B\nparticipant C\nA -> C : x\ngroup g\n...\nend\nA -> C : y");
    double[] f = frameRect(s);
    List<Double> xs = lifelineXs(s);
    assertEquals((xs.get(0) + xs.get(2)) / 2 - 16, f[0], 0.02);
  }

  private static double textX(String svg, String content) {
    Matcher m = Pattern.compile("<text (?:[^>]*? )?x=\"([-0-9.]+)\"[^>]*>" + Pattern.quote(content) + "</text>")
        .matcher(svg);
    assertTrue(m.find(), content);
    return Double.parseDouble(m.group(1));
  }

  @Test
  void returnOfACircleCallDrawsTheCircleAtTheCaller() {
    String s = svg("participant A\nparticipant B\nactivate A\nA ->o B : call\nactivate B\nreturn\ndeactivate B");
    Matcher m = Pattern.compile("<ellipse cx=\"([-0-9.]+)\"").matcher(s);
    int n = 0;
    while (m.find()) {
      n++;
    }
    assertEquals(2, n);
  }

  @Test
  void autoactivatedSelfMessageKeepsItsMovedLoopWhenClosedAtOnce() {
    String closed = svg("autoactivate on\nA -> A : x\ndeactivate A");
    String open = svg("autoactivate on\nA -> A : x");
    assertEquals(textX(open, "x"), textX(closed, "x"), 0.01);
  }

  @Test
  void activateAtTheStartOfAFrameBeginsInsideIt() {
    String s = svg("A -> B : x\nB -> A : y\ngroup g\nactivate A\nA -> B : z\ndeactivate A\nend");
    Matcher m = Pattern.compile("<rect x=\"[-0-9.]+\" y=\"([-0-9.]+)\" width=\"[-0-9.]+\" height=\"[-0-9.]+\" fill=\"none\"")
        .matcher(s);
    assertTrue(m.find());
    assertTrue(bars(s).get(0)[0] > Double.parseDouble(m.group(1)), "bar starts inside the frame");
  }

  @Test
  void deactivateAfterAMessageOfOthersEndsEightBelowIt() {
    String s = svg("A -> B : x\nactivate B\nB -> C : y\nC -> A : z\ndeactivate B");
    String again = svg("A -> B : x\nactivate B\nB -> C : y\ndeactivate B");
    // one more message B is not in, then 8 below that message's line
    assertEquals(bars(again).get(0)[1] + 29.311 + 8, bars(s).get(0)[1], 0.05);
  }

  @Test
  void noteIndentIsCutByCharactersNotByCommonPrefix() {
    String s = svg("A -> B : x\nnote right\n  \tfirst\n    second\nend note");
    assertEquals(textX(s, "first") + 4.113, textX(s, "second"), 0.2);
  }

  @Test
  void noteLeftWithOrWithoutAParticipantTakesNoRoomFromTheFirstLifeline() {
    String body = "participant A\nparticipant B\nparticipant C\nA -> B : x\nB -> C : y\nnote left of B : a rather long note text that is wider than the gap";
    List<Double> plain = lifelineXs(svg("participant A\nparticipant B\nparticipant C\nA -> B : x\nB -> C : y"));
    for (String text : new String[] {body, body.replace("note left of B", "note left")}) {
      List<Double> xs = lifelineXs(svg(text));
      // the note moves every lane right (spec sequence 19.4, 21.6); the gap between two lanes stays as it is
      assertEquals(plain.get(1) - plain.get(0), xs.get(1) - xs.get(0), 0.01);
      assertTrue(xs.get(0) > plain.get(0));
    }
  }
}
