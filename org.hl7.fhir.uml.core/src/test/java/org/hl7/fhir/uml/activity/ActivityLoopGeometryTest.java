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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.UmlRenderer;
import org.hl7.fhir.uml.text.FontGeometryEvidence;
import org.junit.jupiter.api.Test;

/** Loop, partition and decision geometry fitted from the activity probes (decision 0310). */
class ActivityLoopGeometryTest {

  private static final UmlRenderer R = UmlRenderer.builder().build();
  private static final Pattern SIZE = Pattern.compile("width:(\\d+)px;height:(\\d+)px");

  private static String svg(String body) {
    return R.render(RenderRequest.of("@startuml\n" + body + "\n@enduml\n").sourceName("a.puml")).images().get(0).svg();
  }

  private static void size(String svg, int w, int h) {
    Matcher m = SIZE.matcher(svg);
    assertTrue(m.find(), svg);
    assertEquals(w + "x" + h, m.group(1) + "x" + m.group(2), svg);
  }

  @Test
  void repeatExitLabelPushesTheNextElementDown() {
    String s = svg("start\nrepeat\n:A;\nrepeat while (more?) is (yes) not (no)\nstop");
    size(s, 128, 251);
    assertTrue(s.contains("cy=\"220.268\""), s);
  }

  @Test
  void repeatReturnLineClearsTheFirstAction() {
    String s = svg("start\nrepeat :Start action;\n:A;\nrepeat while (more?)\nstop");
    size(s, 149, 249);
    assertTrue(s.contains("x1=\"114.322\""), s);
  }

  @Test
  void conditionlessRepeatReturnsFurtherOut() {
    size(svg("start\nrepeat\n:A;\nrepeat while\nstop"), 98, 239);
  }

  @Test
  void lastBackwardActionWinsAndSitsBesideTheCondition() {
    size(svg("start\nrepeat\n:A;\nbackward :Back one;\nbackward :Back two;\nrepeat while (more?)\nstop"), 182, 249);
    size(svg("start\nrepeat\n:A;\nbackward :Back;\nrepeat while (more?) is (yes)\nstop"), 171, 249);
  }

  @Test
  void whileBackwardPlacesTheActionLevelWithTheHexagonBottom() {
    size(svg("start\nwhile (more?)\n:A;\nbackward :Back;\nendwhile\nstop"), 174, 178);
  }

  @Test
  void actionsInsideARepeatBodyAreSpacedApart() {
    size(svg("start\nrepeat\n:A;\n:B;\nrepeat while (more?)\nstop"), 128, 300);
  }

  @Test
  void actionsInsideAWhileBodyAreSpacedApart() {
    size(svg("start\nwhile (more?) is (yes)\n:A;\n:B;\nendwhile (no)\n:After;\nstop"), 144, 346);
  }

  @Test
  void nestedRepeatReturnLineClearsTheInnerOne() {
    size(svg("start\nrepeat\nrepeat\n:A;\nrepeat while (inner?)\nrepeat while (outer?)\nstop"), 146, 327);
  }

  @Test
  void aWideTitleDecidesTheFrameWidthAndLowersIt() {
    String s = svg("start\npartition \"Long partition name\" {\n:A;\n}\n:After;\nstop");
    size(s, 188, 244);
    assertTrue(s.contains("y=\"45.453\""), s);
  }

  @Test
  void packageReservesRoomRightOfItsFrame() {
    size(svg("start\npackage Pk {\n:A;\n}\nstop"), 104, 197);
  }

  @Test
  void aDecisionInsideAFrameWidensIt() {
    size(svg("start\npartition P {\nif (C?) then (y)\n:A;\nelse (n)\n:B;\nendif\n}\nstop"), 164, 253);
  }

  @Test
  void aSecondTitleLineMakesTheTabTaller() {
    String one = svg("partition \"Line one\" {\n:A;\n}");
    String two = svg("partition \"Line one\\nLine two\" {\n:A;\n}");
    assertTrue(tabBottom(two) > tabBottom(one) + 10, two);
  }

  private static double tabBottom(String s) {
    Matcher m = Pattern.compile("<path d=\"M[^\"]* L[^\"]* L[^\"]* L[0-9.]+,([0-9.]+)\"").matcher(s);
    assertTrue(m.find(), s);
    return Double.parseDouble(m.group(1));
  }

  @Test
  void aBranchThatEndsLeavesNoJoinDiamond() {
    String s = svg("start\nif (Cond?) then (yes)\n:A;\nstop\nelse (no)\n:B;\nendif\n:After;\nstop");
    size(s, 141, 281);
    assertTrue(s.contains("y1=\"170.133\""), s);
    assertTrue(!s.contains("56.519,183.133"), s);
  }

  @Test
  void aDetachedBranchSitsBesideTheDecision() {
    String s = svg("start\nif (C?) then (y)\n:A;\ndetach\nelse (n)\n:B;\nendif\n:After;\nstop");
    size(s, 147, 253);
    assertTrue(FontGeometryEvidence.contains(s, "y=\"49.934\""), s);
    size(svg("start\nif (C?) then (y)\n:A;\nkill\nelse (n)\n:B;\nendif\n:After;\nstop"), 147, 253);
  }

  @Test
  void anElementAfterDetachIsTenBelow() {
    // ACT-11/e: 65 x 195 (the placement model, decision 1377, gives the oracle's width; the old layout was 1 short)
    size(svg("start\n:A;\ndetach\n:B;\nstop"), 65, 195);
  }

  @Test
  void swimlaneWidthsFollowTheContentOrTheTitle() {
    size(svg("|L1|\nstart\n:A;\n|L2|\nstop"), 118, 180);
    String two = svg("|Lane 1\\nsecond line|\nstart\n:A;\n|Lane2|\n:B;\nstop");
    size(two, 220, 255);
    // a multi-line lane title keeps its lines left aligned
    assertTrue(two.contains("x=\"25\""), two);
  }

  @Test
  void aTallNoteInsideAFrameMovesItsContentDown() {
    String plain = svg("partition P {\n:A;\n}");
    String noted = svg("partition P {\n:A;\nnote right\nl1\nl2\nl3\nl4\nend note\n}");
    Matcher a = Pattern.compile("<rect x=\"[0-9.]+\" y=\"([0-9.]+)\" width=\"[0-9.]+\" height=\"([0-9.]+)\" fill=\"none\"").matcher(plain);
    Matcher b = Pattern.compile("<rect x=\"[0-9.]+\" y=\"([0-9.]+)\" width=\"[0-9.]+\" height=\"([0-9.]+)\" fill=\"none\"").matcher(noted);
    assertTrue(a.find() && b.find(), noted);
    // frame = tab + 10 + note height + 12 when the note is taller than the action
    assertEquals(19.488 + 10 + (4 * 15.311 + 10) + 12, Double.parseDouble(b.group(2)), 0.01);
    assertTrue(Double.parseDouble(b.group(2)) > Double.parseDouble(a.group(2)) + 20, noted);
  }

  @Test
  void anEmptyThenBranchDrawsLikeAnIfWithoutElse() {
    size(svg("start\nif (Cond?) then (yes)\nelse (no)\n:B;\nendif\nstop"), 128, 243);
  }

  @Test
  void anElseifChainWithElseKeepsItsAxis() {
    String s = svg("start\nif (C1?) then (yes)\n:A;\nelseif (C2?) then (maybe)\n:B;\nelse (no)\n:C;\nendif\nstop");
    size(s, 215, 228);
    assertTrue(s.contains("cx=\"113.572\""), s);
  }

  @Test
  void emptyConditionHexagonIsTwentyFourWide() {
    String s = svg("start\nif () then (yes)\n:A;\nelse (no)\n:B;\nendif\nstop");
    size(s, 115, 215);
    assertTrue(s.contains("43.14,"), s);
  }
}
