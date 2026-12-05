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

/** Behaviour added in burn-down round 3, lane H (decision 0090). Numbers are from the stored oracle probes. */
class SequenceRound3Test {

  private static List<String> pages(String body) {
    String text = "@startuml\n" + body + "\n@enduml\n";
    Limits limits = Limits.defaults();
    BlockSplitter.Result split = BlockSplitter.split("t.puml", text, limits);
    PreprocessResult pr = new Preprocessor("t.puml", (including, target) -> IncludeResolver.Result.notFound(), limits)
        .preprocess(split.blocks().get(0));
    SequenceRenderer.Result r = SequenceRenderer.render(pr, limits);
    assertEquals(ParseResult.Outcome.SEQUENCE, r.outcome(), r.issues().toString());
    List<String> out = new ArrayList<>();
    r.pages().forEach(p -> out.add(p.svg()));
    return out;
  }

  private static String svg(String body) {
    return pages(body).get(0);
  }

  private static double num(String svg, String regex) {
    Matcher m = Pattern.compile(regex).matcher(svg);
    assertTrue(FontGeometryEvidence.matched(m.find(), svg, regex), regex);
    return Double.parseDouble(m.group(1));
  }

  private static int width(String svg) {
    return (int) num(svg, "viewBox=\"0 0 (\\d+) ");
  }

  @Test
  void returnAfterEveryBarWasDeactivatedAnswersTheFirstCaller() {
    String s = svg("participant U\nparticipant S\nparticipant R\nU -> S : go\nactivate S\nS -> R : ask\n"
        + "activate R\nS -> U : shown\ndeactivate R\ndeactivate S\nreturn");
    // the last message is the return: S -> U (part2 to part1), not U -> S
    int at = s.lastIndexOf("class=\"message\"");
    assertTrue(s.substring(at).startsWith("class=\"message\" data-entity-1=\"part2\" data-entity-2=\"part1\""),
        s.substring(at, at + 90));
  }

  @Test
  void aDottedMessageThatAnswersNoCallOpensNoBarUnderAutoactivate() {
    String s = svg("autoactivate on\nA --> B : note\nA -> B : call");
    // only the second message opens a bar on B
    assertEquals(1, count(s, "fill=\"#FFF\" style=\"stroke:#181818;stroke-width:1;\""));
  }

  @Test
  void anEmptyDividerIsEightHighAndTheNextMessageFollows57Below() {
    String s = svg("A -> B : x\n====\nB -> A : y");
    double m1 = num(s, "<text x=\"28.83\" y=\"([\\d.]+)\"[^>]*>x<");
    double m2 = num(s, "<text x=\"38.83\" y=\"([\\d.]+)\"[^>]*>y<");
    assertEquals(57.31, m2 - m1, 0.02);
  }

  @Test
  void aDividerTextWidensTheCanvasBeyondTheBoxPlus24() {
    String s = svg("A -> B : x\n== phase ==\nB -> A : y");
    assertEquals(103, width(s));
  }

  @Test
  void plainThemeKeepsTheDividerAtTheOuterMargin() {
    String s = svg("!theme plain\nskinparam roundCorner 8\nparticipant Alpha\nparticipant Beta"
        + "\n== Part one ==\nAlpha -> Beta : hello there");
    assertEquals(180, width(s));
    assertTrue(s.matches("(?s).*<rect x=\"10\"[^>]*width=\"159\\.583\" height=\"3\"[^>]*rx=\"4\" ry=\"4\"/>.*"));
  }

  @Test
  void aLabelledBareArrowReservesTheSameRoomAsABracketArrow() {
    String heads = "participant Alpha\nparticipant Beta\n";
    String bare = svg(heads + "Alpha -> : outgoing words\nBeta -> Alpha : back");
    String bracket = svg(heads + "Alpha ->] : outgoing words\nBeta -> Alpha : back");
    String end = "(?s)id=\"msg1\"[^>]*>.*?<line[^>]*x2=\"([0-9.]+)\"";
    assertEquals(153.651, num(bare, end), 0.001);
    assertEquals(num(bracket, end), num(bare, end), 0.001);
    assertEquals(170, width(bare));
  }

  @Test
  void threeEqualsMakeAHeading() {
    String s = svg("A -> B : x\n=== triple ===\nB -> A : y");
    assertTrue(s.contains("font-size=\"17\""), "the divider text is a 17 px heading");
    assertEquals(125, width(s));
  }

  @Test
  void aNumberedMessageWithoutALabelCountsItsBlankText() {
    String plain = svg("A -> B\nB -> A");
    String numbered = svg("autonumber\nA -> B\nB -> A");
    assertEquals(76, width(plain));
    assertEquals(84, width(numbered));
  }

  @Test
  void aSelfMessageLostCrossSitsTenRightOfTheTip() {
    String s = svg("A ->x A : lost");
    assertTrue(FontGeometryEvidence.contains(s, "<line x1=\"27.83\" y1=\""), s);
  }

  @Test
  void aCreateShortcutLowersTheTargetHead() {
    String s = svg("A -> B ** : make\nB -> A : back");
    // B's head starts under the first heads, at the message row: 49.488
    assertTrue(FontGeometryEvidence.contains(s, "y=\"49.488\""), "created head");
  }

  @Test
  void anchorArrowsAreDrawnBeforeAndAfterTheBody() {
    String s = svg("!pragma teoz true\n{a} A -> B : first\nB -> A : mid\n{b} A -> B : last\n{a} <-> {b} : gap");
    assertEquals(2, count(s, ">gap</text>"));
    String anchored = "<line x1=\"([\\d.]+)\" y1=\"72.799\" x2=\"\\1\" y2=\"127.42\"";
    assertTrue(FontGeometryEvidence.matched(Pattern.compile(anchored).matcher(s).find(), s, anchored), s);
  }

  @Test
  void aBarOpenAtANewpageIsDrawnAgainOnTheNextPage() {
    List<String> p = pages("A -> B ++ : one\nnewpage\nB --> A -- : two");
    assertEquals(2, p.size());
    // page two: B's bar from the lifeline top (41.488) down to the message
    assertTrue(FontGeometryEvidence.contains(p.get(1), "<rect x=\"69.125\" y=\"41.488\" width=\"10\" height=\"42.311\""), p.get(1));
  }

  @Test
  void aHeaderAloneLeavesTheHeadsTwelveAndABitBelowTheTop() {
    String s = svg("header H\nA -> B : one");
    assertTrue(FontGeometryEvidence.contains(s, "<rect x=\"10\" y=\"22.777\""), s);
  }

  @Test
  void theBannerWidensTheCanvas() {
    String s = svg("skinparam participantPadding 30\nA -> B : x");
    assertEquals(404, width(s));
  }

  @Test
  void defaultFontSizeReachesTheTitle() {
    String s = svg("skinparam defaultFontSize 20\ntitle T\nA -> B : x");
    int at = s.indexOf("<g class=\"title\"");
    assertTrue(at >= 0, s);
    assertTrue(s.substring(at, at + 200).contains("font-size=\"20\""), s.substring(at, at + 200));
  }

  @Test
  void aTrailingBlankOfATitleLineCountsForItsCentring() {
    String a = svg("title\nwide line here\nshort\nend title\nA -> B : x");
    String b = svg("title\nwide line here\nshort \nend title\nA -> B : x");
    String re = "<text x=\"([\\d.]+)\"[^>]*>short";
    double xa = num(a, re);
    double xb = num(b, re);
    assertTrue(xa - xb > 1.5, xa + " " + xb); // the blank is wider than nothing, so the line sits further left
  }

  @Test
  void theNamedColourMotivationIsPaleBlue() {
    String s = svg("A -> B : x\nnote over B #motivation : n");
    assertTrue(s.contains("fill=\"#CCF\""), s);
  }

  private static int count(String s, String what) {
    int n = 0;
    for (int i = s.indexOf(what); i >= 0; i = s.indexOf(what, i + 1)) {
      n++;
    }
    return n;
  }
}
