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

/** Round 4 lane I behaviours (decision 0100): global Padding on groups and titles, ref on one head, divider frames. */
class SequenceRound4ITest {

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

  /** Width and height of the first group tab path. */
  private static double[] tabPath(String svg) {
    Matcher m = Pattern.compile(
        "<path d=\"M([-0-9.]+),([-0-9.]+) L([-0-9.]+),[-0-9.]+ L[-0-9.]+,[-0-9.]+ L[-0-9.]+,([-0-9.]+)").matcher(svg);
    assertTrue(m.find(), svg);
    double x = Double.parseDouble(m.group(1));
    double y = Double.parseDouble(m.group(2));
    return new double[] {Double.parseDouble(m.group(3)) - x, Double.parseDouble(m.group(4)) - y};
  }

  private static double textY(String svg, String text) {
    Matcher m = Pattern.compile("<text x=\"[-0-9.]+\" y=\"([-0-9.]+)\"[^>]*>" + text + "</text>").matcher(svg);
    assertTrue(m.find(), text);
    return Double.parseDouble(m.group(1));
  }

  private static double headTop(String svg) {
    Matcher m = Pattern.compile("<rect x=\"[-0-9.]+\" y=\"([-0-9.]+)\" width=\"[-0-9.]+\" height=\"[-0-9.]+\" fill=\"#E2E2F0\"")
        .matcher(svg);
    assertTrue(m.find(), svg);
    return Double.parseDouble(m.group(1));
  }

  private static double firstNoneRectX(String svg) {
    Matcher m = Pattern.compile("<rect x=\"([-0-9.]+)\" y=\"[-0-9.]+\" width=\"[-0-9.]+\" height=\"[-0-9.]+\" fill=\"none\"")
        .matcher(svg);
    assertTrue(m.find(), svg);
    return Double.parseDouble(m.group(1));
  }

  @Test
  void paddingGrowsTheGroupTabByTwiceItBothWays() {
    String body = "group g\nA -> B : x\nend";
    double[] plain = tabPath(svg(body));
    double[] padded = tabPath(svg("skinparam Padding 2\n" + body));
    assertEquals(plain[0] + 4, padded[0], 0.01);
    assertEquals(plain[1] + 4, padded[1], 0.01);
  }

  @Test
  void paddingMovesTheTitleDownByItsSizeAndTheBodyByTwice() {
    String plain = svg("title T\nA -> B : x");
    String padded = svg("skinparam Padding 2\ntitle T\nA -> B : x");
    assertEquals(textY(plain, "T") + 2, textY(padded, "T"), 0.01);
    assertEquals(headTop(plain) + 4, headTop(padded), 0.01);
  }

  @Test
  void refOverOneParticipantStartsTwoInsideTheHeadAndRunsRight() {
    String s = svg("participant \"A long head name\" as A\nparticipant B\nA -> B : x\nref over A\n a long reference text here\nend ref");
    Matcher head = Pattern.compile("<rect x=\"([-0-9.]+)\" y=\"[-0-9.]+\" width=\"[-0-9.]+\" height=\"[-0-9.]+\" fill=\"#E2E2F0\"")
        .matcher(s);
    assertTrue(head.find());
    assertEquals(Double.parseDouble(head.group(1)) + 2, firstNoneRectX(s), 0.01);
  }

  @Test
  void frameWithADividerStartsSixteenLeftOfTheHeadNotTheLifeline() {
    String s = svg("actor \"A very long actor name\" as A\nparticipant B\ngroup g\nA -> B : x\n== d ==\nB -> A : y\nend");
    assertEquals(13, firstNoneRectX(s), 0.01);
    Matcher life = Pattern.compile("<line x1=\"([-0-9.]+)\" y1=\"[-0-9.]+\" x2=\"\\1\"").matcher(s);
    assertTrue(life.find());
    assertTrue(Double.parseDouble(life.group(1)) > 13 + 16 + 40, "the lifeline moves right by the head half width");
  }
}
