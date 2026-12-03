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

/** Burn-down round 6 (decision 0140): Padding on self messages and empty else, note before activate, frame ends. */
class SequenceRound6Test {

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

  private static String svgWithInclude(String body, String name, String included) {
    String text = "@startuml\n" + body + "\n@enduml\n";
    Limits limits = Limits.defaults();
    BlockSplitter.Result split = BlockSplitter.split("t.puml", text, limits);
    PreprocessResult pr = new Preprocessor("t.puml",
        (including, target) -> target.equals(name) ? IncludeResolver.Result.found(name, included)
            : IncludeResolver.Result.notFound(), limits).preprocess(split.blocks().get(0));
    SequenceRenderer.Result r = SequenceRenderer.render(pr, limits);
    assertEquals(ParseResult.Outcome.SEQUENCE, r.outcome(), r.issues().toString());
    return r.pages().get(0).svg();
  }

  private static double first(String svg, String regex) {
    Matcher m = Pattern.compile(regex).matcher(svg);
    assertTrue(m.find(), regex + " in " + svg);
    return Double.parseDouble(m.group(1));
  }

  /** The x of the n-th dashed lifeline. */
  private static double lifeline(String svg, int nth) {
    Matcher m = Pattern.compile("<line x1=\"([0-9.]+)\"[^>]*stroke-dasharray").matcher(svg);
    double x = Double.NaN;
    for (int i = 0; i <= nth; i++) {
      assertTrue(m.find(), svg);
      x = Double.parseDouble(m.group(1));
    }
    return x;
  }

  private static double gapBC(String svg) {
    return lifeline(svg, 2) - lifeline(svg, 1);
  }

  private static double textX(String svg, String text) {
    return first(svg, "<text x=\"([0-9.]+)\"[^>]*>" + text + "</text>");
  }

  private static double frameWidth(String svg) {
    return first(svg, "<rect x=\"[0-9.]+\" y=\"[0-9.]+\" width=\"([0-9.]+)\" height=\"[0-9.]+\" fill=\"none\"");
  }

  private static double frameHeight(String svg) {
    return first(svg, "<rect x=\"[0-9.]+\" y=\"[0-9.]+\" width=\"[0-9.]+\" height=\"([0-9.]+)\" fill=\"none\"");
  }

  @Test
  void paddingWidensTheGapBesideASelfMessageLabelByTwoPerUnit() {
    String body = "participant A\nparticipant B\nparticipant C\nA -> B : x\nactivate B\n"
        + "B -> B : a long self message label here\n";
    double plain = gapBC(svg(body));
    double padded = gapBC(svg("skinparam Padding 1\n" + body));
    assertEquals(2, padded - plain, 0.01);
  }

  @Test
  void emptyLastElseBranchUnderPaddingAddsTwoPerUnitToTheFrame() {
    String withElse = svg("skinparam Padding 2\nA -> B : x\ngroup g\nA -> B : y\nelse e\nend\nA -> B : z");
    String noElse = svg("skinparam Padding 2\nA -> B : x\ngroup g\nA -> B : y\nend\nA -> B : z");
    assertTrue(frameHeight(withElse) > frameHeight(noElse) + 4, frameHeight(noElse) + " " + frameHeight(withElse));
  }

  @Test
  void noteRightOfAParticipantThatAnActivateFollowsSitsBesideTheNewBar() {
    String before = svg("A -> B : x\nnote right B : n\nactivate B");
    String already = svg("A -> B : x\nactivate B\nnote right B : n");
    String none = svg("A -> B : x\nnote right B : n");
    assertEquals(textX(already, "n"), textX(before, "n"), 0.01);
    assertEquals(5, (textX(before, "n") - lifeline(before, 1)) - (textX(none, "n") - lifeline(none, 1)), 0.01);
  }

  @Test
  void noteBeforeAnActivateSkipsInterveningDeactivatesOfOthers() {
    String s = svg("A -> B : x\nactivate A\nnote right B : n\ndeactivate A\nactivate B");
    String t = svg("A -> B : x\nactivate A\nactivate B\nnote right B : n");
    assertEquals(textX(t, "n"), textX(s, "n"), 0.01);
  }

  @Test
  void selfLabelOnTheLastParticipantEndsFiveFurtherInsideAFrameWhenItsBarOpenedThere() {
    String withBar = svg("A -> B : x\ngroup g\nactivate B\nA -> B : y\ndeactivate B\nB -> B : a self message label\nend");
    String without = svg("A -> B : x\ngroup g\nA -> B : y\nB -> B : a self message label\nend");
    assertEquals(21, frameRight(withBar) - labelEnd(withBar), 0.01);
    assertEquals(16, frameRight(without) - labelEnd(without), 0.01);
  }

  private static double frameRight(String svg) {
    return first(svg, "<rect x=\"([0-9.]+)\" y=\"[0-9.]+\" width=\"[0-9.]+\" height=\"[0-9.]+\" fill=\"none\"")
        + frameWidth(svg);
  }

  private static double labelEnd(String svg) {
    Matcher m = Pattern.compile("<text x=\"([0-9.]+)\"[^>]*textLength=\"([0-9.]+)\"[^>]*>a self message label</text>")
        .matcher(svg);
    assertTrue(m.find(), svg);
    return Double.parseDouble(m.group(1)) + Double.parseDouble(m.group(2));
  }

  @Test
  void elementsFromAnIncludedFileAreWrittenInWalkOrderNotByFileLine() {
    String s = svgWithInclude("A -> B : one\n!include inc.txt\nA -> B : four", "inc.txt",
        "alt first\nA -> B : two\nend");
    int one = s.indexOf(">one</text>");
    int alt = s.indexOf(">alt</text>");
    int two = s.indexOf(">two</text>");
    int four = s.indexOf(">four</text>");
    assertTrue(one > 0 && one < alt && alt < two && two < four, s);
  }

  @Test
  void paddingMovesTheStickFigureTwoPerUnitAwayFromItsName() {
    String plain = svg("actor A\nA -> A : x");
    String padded = svg("skinparam Padding 1\nactor A\nA -> A : x");
    double e0 = first(plain, "<ellipse cx=\"[0-9.]+\" cy=\"([0-9.]+)\"");
    double e1 = first(padded, "<ellipse cx=\"[0-9.]+\" cy=\"([0-9.]+)\"");
    assertEquals(-2, e1 - e0, 0.01);
  }

  @Test
  void defaultTextAlignmentLeftAlignsTheLinesOfAHeadName() {
    String s = svg("skinparam DefaultTextAlignment left\nparticipant \"Long first line\\nshort\" as A\nA -> A : x");
    assertEquals(textX(s, "Long first line"), textX(s, "short"), 0.01);
    String c = svg("participant \"Long first line\\nshort\" as A\nA -> A : x");
    assertTrue(textX(c, "short") > textX(c, "Long first line") + 10, c);
  }

  @Test
  void numberedItemTextStartsFourThirdsOfTheNumberWidthAfterIt() {
    String s = svg("A -> B : x\nnote left of A\n# one\n## two\nend note");
    double num = first(s, "<text x=\"([0-9.]+)\"[^>]*>1\\.</text>");
    double one = textX(s, "one");
    assertEquals(16.447, one - num, 0.01);
  }

  @Test
  void orderedMarkerIsWrittenBeforeItsItemText() {
    String s = svg("A -> B : x\nnote right of B\n# one\nend note");
    assertTrue(s.indexOf(">1.</text>") < s.indexOf(">one</text>"), s);
  }
}
