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
import org.hl7.fhir.uml.text.FontGeometryEvidence;
import org.junit.jupiter.api.Test;

/** Geometry fits of burn-down round 3, lane G (decision 0083): relative checks on the layout rules. */
class SequenceGeometryRound3Test {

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

  private static double textX(String svg, String content) {
    Matcher m = Pattern.compile("<text (?:[^>]*? )?x=\"([-0-9.]+)\"[^>]*>" + Pattern.quote(content) + "</text>")
        .matcher(svg);
    assertTrue(m.find(), content);
    return Double.parseDouble(m.group(1));
  }

  private static List<Double> lifelineXs(String svg) {
    List<Double> out = new ArrayList<>();
    Matcher m = Pattern.compile("<line x1=\"([-0-9.]+)\"[^>]*stroke-dasharray:5,5").matcher(svg);
    while (m.find()) {
      out.add(Double.parseDouble(m.group(1)));
    }
    return out;
  }

  private static double dividerWidth(String svg) {
    String regex = "<rect [^>]*? width=\"([-0-9.]+)\" height=\"23.311\"[^>]*stroke-width:2";
    Matcher m = Pattern.compile(regex).matcher(svg);
    assertTrue(FontGeometryEvidence.matched(m.find(), svg, regex));
    return Double.parseDouble(m.group(1));
  }

  @Test
  void dividerBoxIsWiderOnlyForBlanksBeforeTheClosingMarker() {
    double tight = dividerWidth(svg("A -> B : x\n==Hello==\nA -> B : y"));
    double leadingOnly = dividerWidth(svg("A -> B : x\n== Hello==\nA -> B : y"));
    double spaced = dividerWidth(svg("A -> B : x\n== Hello ==\nA -> B : y"));
    assertEquals(tight, leadingOnly, 0.01);
    assertEquals(4.285, spaced - tight, 0.01);
  }

  @Test
  void ruleInAParticipantBodyIsTenHigh() {
    String with = svg("participant P [\n  =Title\n  ----\n  body\n]\nP -> P : x");
    String without = svg("participant P [\n  =Title\n  body\n]\nP -> P : x");
    Pattern p = Pattern.compile("<rect x=\"10\" y=\"[-0-9.]+\" width=\"[-0-9.]+\" height=\"([-0-9.]+)\"");
    Matcher a = p.matcher(with);
    Matcher b = p.matcher(without);
    assertTrue(a.find() && b.find());
    assertEquals(10, Double.parseDouble(a.group(1)) - Double.parseDouble(b.group(1)), 0.01);
    // the gap around the rule is not read as blank lines
    assertFalse(with.contains("sans-serif\"> </text>"));
  }

  @Test
  void centredMessagesCentreTheLinesOfAMultiLineLabel() {
    String s = svg("skinparam sequenceMessageAlign center\nA -> B : short\\nmuch longer second line");
    assertTrue(textX(s, "short") > textX(s, "much longer second line") + 5);
  }

  @Test
  void selfMessageEndingAFrameKeepsTheNextLifelineClearOfIt() {
    String label = "a long label for the self message that decides the width";
    List<Double> plain = lifelineXs(svg("participant A\nparticipant B\nA -> A : " + label + "\nA -> B : x"));
    List<Double> framed = lifelineXs(
        svg("participant A\nparticipant B\nalt c\nA -> A : " + label + "\nend\nA -> B : x"));
    assertEquals(18, (framed.get(1) - framed.get(0)) - (plain.get(1) - plain.get(0)), 0.01);
  }

  @Test
  void selfMessageOfAFrameThatContinuesRightDoesNotWidenTheGap() {
    String label = "a long label for the self message that decides the width";
    List<Double> plain = lifelineXs(svg("participant A\nparticipant B\nA -> A : " + label + "\nA -> B : x"));
    List<Double> framed = lifelineXs(
        svg("participant A\nparticipant B\nalt c\nA -> A : " + label + "\nA -> B : y\nend"));
    assertEquals(plain.get(1) - plain.get(0), framed.get(1) - framed.get(0), 0.01);
  }

  @Test
  void barOpenedAndClosedAfterASelfMessageStillMovesItsLabel() {
    String plain = svg("participant A\nA -> A : self call");
    String bar = svg("participant A\nA -> A : self call\nactivate A\ndeactivate A");
    assertEquals(5, textX(bar, "self call") - textX(plain, "self call"), 0.01);
  }

  @Test
  void headsAtBothEndsPushTheLabelClearOfTheLeftHead() {
    String one = svg("A -> B : hello");
    String both = svg("A <-> B : hello");
    assertEquals(10, textX(both, "hello") - textX(one, "hello"), 0.01);
  }

  @Test
  void trailingBlanksOfAHeadBodyLineCountForCentring() {
    String tight = svg("participant P [\n  =Title that is wide\n  ----\n  [x]\n]\nP -> P : m");
    String blanks = svg("participant P [\n  =Title that is wide\n  ----\n  [x]  \n]\nP -> P : m");
    assertEquals(-4.43, textX(blanks, "[x]") - textX(tight, "[x]"), 0.3);
  }
  @Test
  void shortfallOfAWideMessageGoesToItsLastGap() {
    List<Double> narrow = lifelineXs(svg("participant A\nparticipant B\nparticipant C\nA -> B : x\nA -> C : y"));
    List<Double> wide = lifelineXs(svg("participant A\nparticipant B\nparticipant C\nA -> B : x\n"
        + "A -> C : a really quite long label that needs far more room than the two default gaps give it"));
    assertEquals(narrow.get(1) - narrow.get(0), wide.get(1) - wide.get(0), 0.01);
    assertTrue(wide.get(2) - wide.get(1) > narrow.get(2) - narrow.get(1) + 10);
  }

  @Test
  void eachBarOpenedAfterASelfMessageMovesItsLabelFiveMore() {
    String none = svg("participant A\nA -> A : self call");
    String two = svg("participant A\nA -> A : self call\nactivate A\nactivate A");
    assertEquals(10, textX(two, "self call") - textX(none, "self call"), 0.01);
  }

  @Test
  void aTabAtTheEndOfALabelWidensTheGapToTheNextTabStop() {
    // spec sequence 17.9 (round 7): the trailing tab reaches the next 32.906 stop; it replaces the round 3 rule
    List<Double> plain = lifelineXs(svg("participant A\nparticipant B\nA -> B : reply"));
    List<Double> tabbed = lifelineXs(svg("participant A\nparticipant B\nA -> B : reply\\t"));
    assertTrue(tabbed.get(1) - tabbed.get(0) > plain.get(1) - plain.get(0));
  }
}
