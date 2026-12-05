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
import org.hl7.fhir.uml.text.FontGeometryEvidence;
import org.junit.jupiter.api.Test;

/** The crossed {@code end} symbol and the switch lanes, labels and join (decision 0350; ACT-02, ACT-04). */
class ActivitySwitchAndEndTest {

  private static final UmlRenderer R = UmlRenderer.builder().build();

  private static String svg(String body) {
    RenderResult r = R.render(RenderRequest.of("@startuml\n" + body + "\n@enduml\n").sourceName("a.puml"));
    assertFalse(r.hasErrors(), r.issues().toString());
    assertEquals(1, r.images().size());
    return r.images().get(0).svg();
  }

  private static double[] text(String svg, String text) {
    Matcher m = Pattern.compile("<text x=\"([0-9.]+)\" y=\"([0-9.]+)\"[^>]*>" + Pattern.quote(text) + "<").matcher(svg);
    assertTrue(m.find(), text + "\n" + svg);
    return new double[] {Double.parseDouble(m.group(1)), Double.parseDouble(m.group(2))};
  }

  private static final String THREE = "start\nswitch (Test?)\ncase (one)\n:A;\ncase (two)\n:B;\ncase (three)\n:C;\n"
      + "endswitch\nstop";

  @Test
  void endDrawsACrossedCircleAndStopARing() {
    String end = svg("start\n:A;\nend");
    assertTrue(FontGeometryEvidence.contains(end, "<ellipse cx=\"30.14\" cy=\"119.133\" rx=\"10\" ry=\"10\" fill=\"none\""), end);
    assertTrue(end.contains("stroke-width:1.5;"), end);
    assertTrue(end.contains("<line x1=\"23.952\" y1=\"112.946\" x2=\"36.327\" y2=\"125.32\""), end);
    assertTrue(end.contains("<line x1=\"36.327\" y1=\"112.946\" x2=\"23.952\" y2=\"125.32\""), end);
    assertFalse(end.contains("rx=\"11\""), end);
    String stop = svg("start\n:A;\nstop");
    assertTrue(stop.contains("rx=\"11\""), stop);
    assertFalse(stop.contains("stroke-width:2.5;"), stop);
  }

  @Test
  void anElementAfterAnEndFollowsTenBelowWithoutAnEdge() {
    String s = svg("start\n:A;\nend\nstop");
    // crossed circle 109.133 to 129.133, stop ring centred 21 lower (ACT-02/i)
    assertTrue(FontGeometryEvidence.contains(s, "<ellipse cx=\"30.14\" cy=\"150.133\" rx=\"11\" ry=\"11\""), s);
    assertFalse(s.contains("y1=\"129.133\""), s);
  }

  @Test
  void caseLabelsStartAtTheirLaneLineAndWidenTheLanes() {
    String s = svg(THREE);
    // ACT-04/a: the label's left edge is the lane's vertical line; the lanes stand a label width + 20 apart
    assertEquals(30.14, text(s, "one")[0], 0.001);
    assertEquals(78.628, text(s, "two")[0], 0.001);
    assertEquals(132.126, text(s, "three")[0], 0.001);
    assertEquals(95.112, text(s, "one")[1], 0.001);
    assertEquals(96.112, text(s, "two")[1], 0.001);
    assertTrue(s.contains("<line x1=\"30.14\" y1=\"67\" x2=\"30.14\" y2=\"114.91\""), s);
    assertTrue(s.contains("<rect x=\"65.177\" y=\"114.91\""), s);
    assertTrue(s.contains("<rect x=\"117.974\" y=\"114.91\""), s);
  }

  @Test
  void aMiddleCaseEntersTheTopOfTheJoin() {
    String s = svg(THREE);
    // ACT-04/a: down 5, across to the axis, down into the diamond's top; the outer cases enter the side tips
    assertTrue(FontGeometryEvidence.contains(s, "<line x1=\"78.628\" y1=\"149.043\" x2=\"78.628\" y2=\"154.043\""), s);
    assertTrue(s.contains("<line x1=\"78.628\" y1=\"154.043\" x2=\"85.575\" y2=\"154.043\""), s);
    assertTrue(s.contains("<line x1=\"85.575\" y1=\"154.043\" x2=\"85.575\" y2=\"169.043\""), s);
    assertTrue(s.contains("<polygon points=\"81.575,159.043,85.575,169.043,89.575,159.043,85.575,163.043\""), s);
    assertTrue(s.contains("<line x1=\"30.14\" y1=\"181.043\" x2=\"73.575\" y2=\"181.043\""), s);
    assertTrue(s.contains("<line x1=\"132.126\" y1=\"181.043\" x2=\"97.575\" y2=\"181.043\""), s);
  }

  @Test
  void twoCasesStandFifteenBeyondTheHexagonTips() {
    String s = svg("start\nswitch (Test?)\ncase (one)\n:A;\ncase (two)\n:B;\nendswitch\nstop");
    // ACT-04/b
    assertTrue(FontGeometryEvidence.contains(s, "<line x1=\"45.14\" y1=\"67\" x2=\"30.14\" y2=\"67\""), s);
    assertTrue(s.contains("<line x1=\"96.586\" y1=\"67\" x2=\"111.586\" y2=\"67\""), s);
    assertEquals(111.586, text(s, "two")[0], 0.001);
    assertEquals(100.455, text(s, "two")[1], 0.001);
    assertTrue(s.contains("<rect x=\"98.135\" y=\"121.955\""), s);
  }

  @Test
  void anUnlabelledCaseStartsOneLabelLineHigher() {
    String s = svg("start\nswitch (Test?)\ncase (one)\n:A;\ncase (two)\n:B;\ncase ()\n:Z;\nendswitch\nstop");
    // ACT-04/c
    assertTrue(FontGeometryEvidence.contains(s, "<rect x=\"118.675\" y=\"101.955\""), s);
    assertTrue(s.contains("<rect x=\"69.852\" y=\"114.91\""), s);
    assertEquals(82.952, text(s, "two")[0], 0.001);
  }
}
