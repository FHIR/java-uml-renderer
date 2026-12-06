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

import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderResult;
import org.hl7.fhir.uml.UmlRenderer;
import org.junit.jupiter.api.Test;

/** Content details of new-syntax activity diagrams (decisions 0320 and 0321). */
class ActivityContentTest {

  private static final UmlRenderer R = UmlRenderer.builder().build();

  private static String svg(String body) {
    RenderResult r = R.render(RenderRequest.of("@startuml\n" + body + "\n@enduml\n").sourceName("a.puml"));
    assertFalse(r.hasErrors(), r.issues().toString());
    assertEquals(1, r.images().size());
    return r.images().get(0).svg();
  }

  private static int count(String s, String what) {
    int n = 0;
    for (int i = s.indexOf(what); i >= 0; i = s.indexOf(what, i + 1)) {
      n++;
    }
    return n;
  }

  @Test
  void quotedNameArrowsRenderAsLinkedBoxes() {
    String s = svg("title T\n\"A\" -[#red]r->[go] \"B\"\n\"B\" -d-> \"C\"");
    assertEquals(2, count(s, "class=\"link\""), s);
    assertEquals(3, count(s, "rx=\"12.5\""), s);
    assertTrue(s.contains(">go<"), s);
    assertTrue(s.contains("#F00"), s);
  }

  @Test
  void repeatedColourNoticesAreDrawnOnce() {
    String s = svg("start\n#pink:one;\n#pink:one;\nstop");
    assertEquals(1, count(s, "Colour\u00A0not\u00A0drawn"), s);
  }

  @Test
  void multiLineColourActionGetsTheShortNotice() {
    String s = svg("start\n#pink:first\nsecond;\nstop");
    assertTrue(s.contains("multiline\u00A0action"), s);
    assertFalse(s.contains("Colour\u00A0not\u00A0drawn"), s);
  }

  @Test
  void writtenBackslashNKeepsLiteralInMultiLineAction() {
    String multi = svg("start\n:a\\nb\nc;\nstop");
    assertTrue(multi.contains("a\\nb"), multi);
    String single = svg("start\n:a\\nb;\nstop");
    assertFalse(single.contains("a\\nb"), single);
  }

  @Test
  void titleWithColonIsATitle() {
    String s = svg("title: Hello there\nstart\n:A;\nstop");
    assertTrue(s.contains("class=\"title\""), s);
    assertTrue(s.contains("Hello there"), s);
    assertFalse(s.contains(">: Hello"), s);
  }

  @Test
  void participantPaddingDrawsTheStyleNotice() {
    String s = svg("skinparam ParticipantPadding 50\nstart\n:A;\nstop");
    assertTrue(s.contains("ParticipantPadding\u00A0is\u00A0ignored"), s);
    assertTrue(s.contains("#FFC"), s);
  }

  @Test
  void startAndStopKeepTheirRingColour() {
    String s = svg("skinparam ActivityStartColor green\nskinparam ActivityEndColor blue\nstart\n:A;\nstop");
    assertTrue(s.contains("fill=\"#008000\" style=\"stroke:#222;"), s);
    assertFalse(s.contains("#00F"), s);
  }

  @Test
  void defaultFontSizeDoesNotResizeTheTitleButResizesBranchLabels() {
    String s = svg("skinparam defaultFontSize 16\ntitle Big\nstart\nif (c?) then (yes)\n:A;\nendif\nstop");
    assertTrue(s.contains("font-weight=\"700\">Big"), s);
    assertTrue(s.matches("(?s).*font-size=\"14\"[^>]*font-weight=\"700\">Big.*"), s);
    assertTrue(s.matches("(?s).*font-size=\"16\"[^>]*>yes<.*"), s);
  }

  @Test
  void plainThemeDrawsBlackOutlinesOnWhite() {
    String s = svg("!theme plain\nstart\n:A;\nif (x?) then (y)\n:B;\nendif\nstop");
    assertFalse(s.contains("#F1F1F1") || s.contains("#181818") || s.contains("#222"), s);
    assertTrue(s.contains("Verdana"), s);
  }

  @Test
  void decisionsFollowTheActivityColoursUnlessTheyHaveTheirOwn() {
    String own = svg("skinparam activity {\nBackgroundColor #ABCDEF\n}\nstart\nif (x?) then (y)\n:B;\nendif\nstop");
    assertEquals(3, count(own, "fill=\"#ABCDEF\""), own);
    String other = svg("skinparam activity {\nBackgroundColor #ABCDEF\nDiamondBackgroundColor #123456\n}\n"
        + "start\nif (x?) then (y)\n:B;\nendif\nstop");
    assertTrue(other.contains("fill=\"#123456\""), other);
  }

  @Test
  void activityArrowColourAppliesToEdges() {
    String s = svg("skinparam activity {\nArrowColor #111827\n}\nstart\n:A;\nstop");
    assertTrue(s.contains("stroke:#111827"), s);
  }

  @Test
  void conditionTextUsesActivityFontSizeButBranchLabelsUseTheDefault() {
    String s = svg("skinparam activity {\nFontSize 10\n}\nstart\nif (cond?) then (yes)\n:B;\nendif\nstop");
    assertTrue(s.matches("(?s).*font-size=\"10\"[^>]*>cond\\?<.*"), s);
    assertTrue(s.matches("(?s).*font-size=\"11\"[^>]*>yes<.*"), s);
  }

  @Test
  void legendKeepsIndentationAndDropsItsFillWhenThePageHasAColour() {
    String s = svg("skinparam backgroundColor white\nskinparam roundcorner 10\nlegend\n  a\n    b\nendlegend\nstart\n:A;\nstop");
    assertTrue(s.contains("rx=\"5\""), s);
    assertTrue(s.contains("fill=\"none\" style=\"stroke:#000;stroke-width:1;\""), s);
  }

  @Test
  void styleBlockOnTheDiagramColoursStartActionAndStop() {
    String s = svg("<style>\nactivityDiagram {\n  BackgroundColor lightblue\n}\n</style>\nstart\n:A;\nstop");
    assertEquals(4, count(s, "fill=\"#ADD8E6\""), s);
  }

  @Test
  void singleLineStyleRulesAndClassRulesWork() {
    String s = svg("<style>\nactivityDiagram {\n  start { BackgroundColor red }\n  .task {\n    BackgroundColor pink\n  }\n}\n"
        + "</style>\nstart\n:A; <<task>>\nstop");
    assertTrue(s.contains("fill=\"#F00\""), s);
    assertTrue(s.contains("fill=\"#FFC0CB\""), s);
  }

  @Test
  void decisionTextColourIsNotUsedForBranchLabels() {
    String s = svg("skinparam ActivityDiamondFontColor blue\nstart\nif (C?) then (y)\n:A;\nendif\nstop");
    assertTrue(s.matches("(?s).*fill=\"#00F\"[^>]*>C\\?<.*"), s);
    assertTrue(s.matches("(?s).*fill=\"#000\"[^>]*>y<.*"), s);
  }

  @Test
  void scaleToWidthDoesNotEnlargeBeyondFour() {
    String s = svg("scale 800 width\nstart\n:A;\nstop");
    assertTrue(s.contains("font-size=\"48\""), s);
  }
}
