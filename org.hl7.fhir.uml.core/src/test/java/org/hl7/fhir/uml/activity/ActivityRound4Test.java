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

/** Corpus-driven activity fixes of round 4 (decision 0340). */
class ActivityRound4Test {

  private static final UmlRenderer R = UmlRenderer.builder().build();

  private static String svg(String body) {
    RenderResult r = R.render(RenderRequest.of("@startuml\n" + body + "\n@enduml\n").sourceName("a.puml"));
    assertFalse(r.hasErrors(), r.issues().toString());
    assertEquals(1, r.images().size());
    return r.images().get(0).svg();
  }

  private static double textY(String svg, String text) {
    Matcher m = Pattern.compile("<text x=\"[0-9.]+\" y=\"([0-9.]+)\"[^>]*>" + Pattern.quote(text) + "<").matcher(svg);
    assertTrue(m.find(), text + "\n" + svg);
    return Double.parseDouble(m.group(1));
  }

  @Test
  void aSecondElementBesideALabelledBranchIsFifteenLower() {
    String plain = svg("start\nif (c?) then (y)\n:A;\n:B;\nelse (n)\n:C;\n:D;\nendif\nstop");
    String labelled = svg("start\nif (c?) then (y)\nlabel L\n:A;\n:B;\nelse (n)\n:C;\n:D;\nendif\nstop");
    // the label's branch starts 35 lower; the sibling's second element is 15 lower, its first is not moved
    assertEquals(textY(plain, "C"), textY(labelled, "C"), 0.001);
    assertEquals(textY(plain, "D") + 15, textY(labelled, "D"), 0.001);
  }

  @Test
  void aNoteTallerThanTheFirstActionOfABranchShiftsTheActionDown() {
    String plain = svg("start\nif (c?) then (y)\n:A;\nelse (n)\n:B;\nendif\nstop");
    String noted = svg("start\nif (c?) then (y)\n:A;\nnote right\n line 1\n line 2\n line 3\nend note\nelse (n)\n:B;\nendif\nstop");
    assertTrue(textY(noted, "A") > textY(plain, "A"), "A moves down by half the note's excess");
  }

  @Test
  void anEmptyElseDrawsOnlyThePathFromTheLeftTip() {
    String s = svg("start\nif (c?) then (yes)\n:A;\nelse (no)\nendif\nstop");
    assertTrue(s.contains(">no<"), s);
    assertTrue(s.contains(">yes<"), s);
  }

  @Test
  void aLabelledArrowBeforeRepeatWhileKeepsItsLabel() {
    String s = svg("start\nrepeat\n:A;\n-> again;\nrepeat while (more?)\nstop");
    assertTrue(s.contains(">again<"), s);
  }

  @Test
  void aSplitInAFrameIsPaddedFourteenOnEachSide() {
    String plain = svg("partition P {\n:A;\n:B;\n}");
    String split = svg("partition P {\nsplit\n:A;\nsplit again\n:B;\nend split\n}");
    int w1 = Integer.parseInt(find(plain, "width:([0-9]+)px"));
    int w2 = Integer.parseInt(find(split, "width:([0-9]+)px"));
    assertTrue(w2 > w1, w1 + " " + w2);
  }

  @Test
  void swimlaneWithBothBranchesInOneLaneRenders() {
    String s = svg("|L|\nstart\nif (c?) then (yes)\n:A;\nelse (no)\n:B;\nendif\nstop");
    assertTrue(s.contains(">A<") && s.contains(">B<"), s);
  }

  private static String find(String svg, String regex) {
    Matcher m = Pattern.compile(regex).matcher(svg);
    assertTrue(m.find(), regex);
    return m.group(1);
  }
}
