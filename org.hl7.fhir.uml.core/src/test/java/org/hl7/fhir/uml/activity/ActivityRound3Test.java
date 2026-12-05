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
package org.hl7.fhir.uml.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderResult;
import org.hl7.fhir.uml.UmlRenderer;
import org.junit.jupiter.api.Test;

/** Corpus-driven activity fixes of round 3 (decision 0330). */
class ActivityRound3Test {

  private static final UmlRenderer R = UmlRenderer.builder().build();

  private static String svg(String body) {
    RenderResult r = R.render(RenderRequest.of("@startuml\n" + body + "\n@enduml\n").sourceName("a.puml"));
    assertFalse(r.hasErrors(), r.issues().toString());
    assertEquals(1, r.images().size());
    return r.images().get(0).svg();
  }

  private static double first(String svg, String regex) {
    Matcher m = Pattern.compile(regex).matcher(svg);
    assertTrue(m.find(), regex + "\n" + svg);
    return Double.parseDouble(m.group(1));
  }

  @Test
  void titleBaselineAndWidthFollowTheOracle() {
    String s = svg("title My Title\nstart\n:A;\nstop");
    assertEquals(33.535, first(s, "<text x=\"[0-9.]+\" y=\"([0-9.]+)\""), 0.001, s);
    // 20 + 58.126 + 20 plus 2 (ACT-16/a): the canvas is 100 wide and the title starts at x = 20
    assertTrue(s.contains("width:100px"), s);
    assertEquals(20, first(s, "<text x=\"([0-9.]+)\""), 0.001, s);
  }

  @Test
  void aTitleAddsOnlyItsOwnHeightToTheCanvas() {
    double plain = first(svg("start\n:A;\nstop"), "height:([0-9]+)px");
    double titled = first(svg("title My Title\nstart\n:A;\nstop"), "height:([0-9]+)px");
    // title height 16.3 plus 21 (6 below it, 15 over the body margin): rounded once
    assertEquals(plain + 37, titled, 0.5);
  }

  @Test
  void aTopLegendWithoutATitleStartsTwentyTwoDown() {
    String s = svg("legend top\n a\nendlegend\nstart\n:A;\nstop");
    assertEquals(22, first(s, "<rect x=\"[0-9.]+\" y=\"([0-9.]+)\""), 0.001, s);
  }

  @Test
  void continuationLinesKeepOnlyTheirIndentBeyondTheLeastIndentedLine() {
    String flat = svg("  :one\n  two;");
    String indented = svg("  :one\n      two;");
    double a = first(flat, "<text x=\"([0-9.]+)\"[^>]*>two<");
    double b = first(indented, "<text x=\"([0-9.]+)\"[^>]*>two<");
    // four extra spaces count, the statement's own two do not
    assertTrue(b - a > 8 && b - a < 20, "dx " + (b - a));
  }

  @Test
  void skinparamPaddingGrowsActionBoxesOnEverySide() {
    double plain = first(svg("start\n:Hello;\nstop"), "<rect x=\"[0-9.]+\" y=\"[0-9.]+\" width=\"([0-9.]+)\"");
    double padded = first(svg("skinparam Padding 2\nstart\n:Hello;\nstop"),
        "<rect x=\"[0-9.]+\" y=\"[0-9.]+\" width=\"([0-9.]+)\"");
    assertEquals(plain + 4, padded, 0.001);
  }

  @Test
  void elementHorizontalAlignmentCentersActionLines() {
    String left = svg("start\n:A long first line\nb;\nstop");
    String centered = svg("<style>\nelement {HorizontalAlignment center}\n</style>\nstart\n:A long first line\nb;\nstop");
    assertEquals(first(left, "<text x=\"([0-9.]+)\"[^>]*>b<"), first(left, "<text x=\"([0-9.]+)\"[^>]*>A long"), 0.001);
    assertTrue(first(centered, "<text x=\"([0-9.]+)\"[^>]*>b<") > first(centered, "<text x=\"([0-9.]+)\"[^>]*>A long") + 20);
  }

  @Test
  void aLabelOpeningABranchPushesItsFirstElementThirtyFiveDown() {
    String without = svg("start\nif (c?) then (y)\n:A;\nelse (n)\n:B;\nendif\nstop");
    String with = svg("start\nif (c?) then (y)\nlabel L\n:A;\nelse (n)\n:B;\nendif\nstop");
    String re = "<rect x=\"[0-9.]+\" y=\"([0-9.]+)\"";
    assertEquals(first(without, re) + 35, first(with, re), 0.001, with);
  }

  @Test
  void aFloatingNoteStaysTwentyFromItsOwnActionUnderAWiderOne() {
    // spec activity 22.5, ACT-12-placement-notes-side/nfl: the wider action above covers the gap, so it keeps its 20
    String s = svg("start\n:A very wide action here;\n:Hi;\nfloating note right: n\nstop");
    Matcher m = Pattern.compile("<rect x=\"([0-9.]+)\" y=\"[0-9.]+\" width=\"([0-9.]+)\"").matcher(s);
    assertTrue(m.find() && m.find(), s);
    double hiRight = Double.parseDouble(m.group(1)) + Double.parseDouble(m.group(2));
    double noteX = first(s, "<path d=\"M([0-9.]+),");
    assertEquals(hiRight + 20, noteX, 0.01, s);
  }

  @Test
  void aNoteBarelyTallerThanItsActionStillKeepsTheFrameOffsetOfSixteen() {
    String one = svg("partition \"P\" {\n:A\nB;\nnote right\n  x\n  y\n  z\nend note\n}");
    String two = svg("partition \"P\" {\n:A\nB;\nnote right\n  x\n  y\nend note\n}");
    double a = first(one, "<rect x=\"[0-9.]+\" y=\"([0-9.]+)\" width=\"[0-9.]+\" height=\"[0-9.]+\" fill=\"#F1F1F1\"");
    double b = first(two, "<rect x=\"[0-9.]+\" y=\"([0-9.]+)\" width=\"[0-9.]+\" height=\"[0-9.]+\" fill=\"#F1F1F1\"");
    // the two line note is shorter than the action: the content sits at the plain offset; the three line note
    // (excess below 6) stays at tab + 16, never above it
    assertTrue(a >= b - 1.0, a + " " + b);
  }
}
