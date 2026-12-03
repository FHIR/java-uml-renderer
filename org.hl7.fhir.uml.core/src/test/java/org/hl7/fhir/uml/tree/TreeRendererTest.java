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
package org.hl7.fhir.uml.tree;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderResult;
import org.hl7.fhir.uml.UmlRenderer;
import org.junit.jupiter.api.Test;

/** Mindmap and WBS through the public entry point (MM-01..10, WBS-01). */
class TreeRendererTest {

  private static final UmlRenderer R = UmlRenderer.builder().build();

  private static RenderResult render(String kind, String body) {
    return R.render(RenderRequest.of("@start" + kind + "\n" + body + "\n@end" + kind + "\n").sourceName("t.puml"));
  }

  private static String svg(String kind, String body) {
    RenderResult r = render(kind, body);
    assertFalse(r.hasErrors(), r.issues().toString());
    assertEquals(1, r.images().size());
    return r.images().get(0).svg();
  }

  private static int count(String svg, String needle) {
    Matcher m = Pattern.compile(Pattern.quote(needle)).matcher(svg);
    int n = 0;
    while (m.find()) {
      n++;
    }
    return n;
  }

  @Test
  void aMindmapDrawsOneRoundedBoxPerNodeAndOneConnectorPerLink() {
    String s = svg("mindmap", "* R\n** A\n*** A1\n** B");
    assertTrue(s.contains("data-diagram-type=\"MINDMAP\""));
    assertEquals(4, count(s, "rx=\"12.5\""));
    assertEquals(3, count(s, "<path "));
  }

  @Test
  void plusAndMinusPlaceChildrenOnBothSides() {
    String s = svg("mindmap", "+ R\n++ A\n-- B");
    assertEquals(3, count(s, "<rect "));
  }

  @Test
  void boxlessNodesHaveNoRectangle() {
    String s = svg("mindmap", "* R\n**_ A\n**_ B");
    assertEquals(1, count(s, "<rect "));
  }

  @Test
  void aStyleBlockColoursNodes() {
    String s = svg("mindmap", "<style>\nmindmapDiagram {\n  node {\n    BackgroundColor lightblue\n  }\n}\n</style>\n* R\n** A");
    assertTrue(s.contains("fill=\"#ADD8E6\""), s);
  }

  @Test
  void aSkippedLevelIsAnError() {
    RenderResult r = render("wbs", "* R\n**** skip");
    assertTrue(r.hasErrors());
  }

  @Test
  void aSecondWbsRootIsAnError() {
    RenderResult r = render("wbs", "* R1\n** A\n* R2");
    assertTrue(r.hasErrors());
  }

  @Test
  void aWbsIsAnOrgChartWithSquareBoxes() {
    String s = svg("wbs", "* R\n** A\n*** A1\n** B");
    assertTrue(s.contains("data-diagram-type=\"WBS\""));
    assertEquals(4, count(s, "<rect "));
    assertEquals(0, count(s, "rx="));
    assertTrue(count(s, "<line ") >= 6);
  }

  @Test
  void aLoneWbsRootGetsAStub() {
    String s = svg("wbs", "* Only");
    assertEquals(1, count(s, "<rect "));
    assertEquals(1, count(s, "<line "));
  }

  @Test
  void deeperSubtreesMakeTheMindmapTaller() {
    String flat = svg("mindmap", "* R\n** A\n** B\n** C");
    String deep = svg("mindmap", "* R\n** A\n*** A1\n*** A2\n*** A3\n** B\n** C");
    assertTrue(height(deep) > height(flat));
  }

  private static int height(String svg) {
    Matcher m = Pattern.compile("viewBox=\"0 0 (\\d+) (\\d+)\"").matcher(svg);
    assertTrue(m.find());
    return Integer.parseInt(m.group(2));
  }

  @Test
  void hostileInputNeverThrows() {
    RenderResult r = render("mindmap", "*\n**\n" + "*".repeat(5000) + " x\n<style>\n{{{{\n");
    assertTrue(r.images().size() <= 1);
  }
}
