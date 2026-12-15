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
package org.hl7.fhir.uml.graph.clazz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderResult;
import org.hl7.fhir.uml.UmlRenderer;
import org.hl7.fhir.uml.graph.FlatFanSvg;
import org.junit.jupiter.api.Test;

/** The class renderer through the public API: numbering, markers, DOM order and the rules of decision 0701. */
class ClassRendererTest {

  private static final UmlRenderer R = UmlRenderer.builder().build();
  private static final String[] ATTACHMENT_LINKS = {
      "A -- B", "A <|. C", "B <|. D", "A -r[hidden]-> B", "B -d[hidden]-> D"
  };

  private static String svg(String... lines) {
    RenderResult r = R.render(RenderRequest.of("@startuml\n" + String.join("\n", lines) + "\n@enduml\n"));
    assertTrue(r.issues().isEmpty(), r.issues().toString());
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

  private static String link(int from, int to, String type, int id) {
    return String.format("data-entity-1=\"ent%04d\" data-entity-2=\"ent%04d\" data-link-type=\"%s\" id=\"lnk%d\"",
        from, to, type, id);
  }

  @Test
  void entitiesAndLinksAreNumberedInCreationOrder() {
    String s = svg("class A", "class B", "A --> B");
    assertTrue(s.contains("data-qualified-name=\"A\" id=\"ent0001\""), s);
    assertTrue(s.contains("data-qualified-name=\"B\" id=\"ent0002\""), s);
    assertTrue(s.contains(link(1, 2, "dependency", 3)), s);
  }

  @Test
  void flatFanStartsAtTheWrittenOriginIncludingAnOriginWithAHead() {
    String s = svg("skinparam nodesep 100", "class A", "class B",
        "A -right-> B", "B -right-> A", "A <|-r- B");
    var routes = Pattern.compile("<g class=\"link\"[^>]*>\\s*<polygon points=\"([\\d.]+),([\\d.]+),[^\"]*\"[^>]*>\\s*"
        + "<path d=\"M([\\d.]+),([\\d.]+) C(?:[\\d.]+,){4}([\\d.]+),[\\d.]+\"").matcher(s);
    assertTrue(routes.find(), s);
    assertTrue(Double.parseDouble(routes.group(3)) < Double.parseDouble(routes.group(5)), s);
    assertTrue(routes.find(), s);
    assertTrue(Double.parseDouble(routes.group(3)) > Double.parseDouble(routes.group(5)), s);
    assertTrue(routes.find(), s);
    double tip = Double.parseDouble(routes.group(1));
    double start = Double.parseDouble(routes.group(3));
    assertTrue(tip < start && start < Double.parseDouble(routes.group(5)), s);
    assertEquals(16.8, Math.hypot(start - tip,
        Double.parseDouble(routes.group(4)) - Double.parseDouble(routes.group(2))), 0.002);
  }

  @Test
  void memberQualifiedFlatLinksFanOutAndKeepTheirArrowheads() {
    String s = svg("skinparam nodesep 100", "class A {", "f", "g", "}", "class B {", "x", "y", "}",
        "A::f -r-> B::x", "B::x -l[hidden]-> A::f", "B::y .l.> A::g");
    var routes = Pattern.compile("<g class=\"link\"[^>]*>\\s*<polygon points=\"([\\d.]+),[^\"]*\"[^>]*>\\s*"
        + "<path d=\"M([\\d.]+),([\\d.]+) C[^\"]*\"[^>]*>").matcher(s);
    assertTrue(routes.find(), s);
    double rightTip = Double.parseDouble(routes.group(1));
    double lowerStart = Double.parseDouble(routes.group(3));
    assertTrue(routes.find(), s);
    double leftTip = Double.parseDouble(routes.group(1));
    double upperStart = Double.parseDouble(routes.group(3));
    assertTrue(leftTip < Double.parseDouble(routes.group(2)), s);
    assertTrue(rightTip > Double.parseDouble(routes.group(2)), s);
    assertTrue(lowerStart > upperStart, s);
    assertTrue(routes.group().contains("stroke-dasharray:7,7"), s);
    assertEquals(2, count(s, "class=\"link\""), s);
  }

  @Test
  void classCirclesFanFromTheirMeasuredSlotsAboveTheNames() throws Exception {
    var fan = new FlatFanSvg(svg("circle A", "circle B", "A -r-> B", "A -r-> B", "A -r-> B"));
    var circle = FlatFanSvg.element(fan.entity("A"), "ellipse", 0);
    double cx = FlatFanSvg.number(circle, "cx");
    double cy = FlatFanSvg.number(circle, "cy");
    var links = fan.strands();
    assertEquals(3, links.size());
    for (var link : links) {
      assertEquals(cx + 9, link.start().x(), 0.001);
    }
    assertTrue(links.get(0).start().y() > cy + 4);
    assertEquals(cy + 3, links.get(1).start().y(), 0.001);
    assertTrue(links.get(2).start().y() < cy);
  }

  @Test
  void fannedMapRowsUseDependencyArrowheadsWithFivePixelInsets() throws Exception {
    var fan = new FlatFanSvg(svg("object T", "map M {", "a *-> T", "b *-> T", "c *-> T", "}"));
    var map = fan.rect("M");
    var target = fan.rect("T");
    var links = fan.strands();
    assertEquals(3, links.size());
    for (var link : links) {
      assertEquals(fan.entity("M").getAttribute("id"), link.origin());
      assertEquals(fan.entity("T").getAttribute("id"), link.target());
      assertEquals(map.x() + Math.round(map.width()), link.start().x(), 0.001);
      assertTrue(link.tip().x() >= target.x(), link.toString());
      assertEquals(5, FlatFanSvg.distance(link.tip(), link.end()), 0.002);
      assertEquals(link.end(), link.notch());
    }
    assertEquals(target.x(), links.get(1).tip().x(), 0.001);
    assertEquals(target.centerY(), links.get(1).tip().y(), 0.51);
    assertTrue(links.get(0).start().y() > links.get(1).start().y() + 1);
    assertTrue(links.get(2).start().y() < links.get(1).start().y() - 1);
    var single = new FlatFanSvg(svg("object T", "map M {", "a *-> T", "}")).strands().get(0);
    assertEquals(12, FlatFanSvg.distance(single.tip(), single.notch()), 0.002);
  }

  @Test
  void implicitShortcutWithAbsorbedHiddenRankHintKeepsItsRoute() throws Exception {
    // LAY-22/a places A between P and C in the reference. Our layout places C in the middle.
    String s = svg("class A", "class H", "P -- A", "P <|. C", "A <|. C", "P -r[hidden]-> A",
        "P -d[hidden]-> C", "A -d[hidden]-> C");
    var drawing = new FlatFanSvg(s);
    var p = drawing.rect("P");
    var c = drawing.rect("C");
    assertTrue(p.right() < c.x() && c.right() < drawing.rect("A").x(), s);
    var link = Pattern.compile("<g class=\"link\" data-entity-1=\"ent0003\" data-entity-2=\"ent0005\"[^>]*>"
        + "\\s*<polygon points=\"([\\d.]+),([\\d.]+),").matcher(s);
    assertTrue(link.find(), s);
    assertEquals(p.right(), Double.parseDouble(link.group(1)), 0.001);
    assertEquals(p.centerY(), Double.parseDouble(link.group(2)), 0.001);
  }

  /** TXT-05 official output: {@code url of X is [[...]]} wraps the class the same way {@code class X [[...]]} does. */
  @Test
  void urlOfLinksTheWholeClassLikeTheInlineLink() {
    String byUrlOf = svg("class Patient", "url of Patient is [[http://example.org/patient.html{Patient}]]");
    String inline = svg("class Patient [[http://example.org/patient.html{Patient}]]");
    assertTrue(byUrlOf.contains("<g class=\"entity\" data-qualified-name=\"Patient\" id=\"ent0001\" data-source-line=\"1\">"
        + "\n<a target=\"_top\" href=\"http://example.org/patient.html\""), byUrlOf);
    assertTrue(byUrlOf.contains("title=\"Patient\" xlink:title=\"Patient\">\n<rect "), byUrlOf);
    assertEquals(inline, byUrlOf);
    // before the declaration, inside a package, as "url for", and an object: the same link
    assertTrue(svg("url of A is [[http://e.org/a]]", "class A", "class B", "A --> B")
        .contains("href=\"http://e.org/a\""));
    assertTrue(svg("package p {", "class A", "}", "url of A is [[http://e.org/a]]").contains("href=\"http://e.org/a\""));
    assertTrue(svg("class A", "url for A [[http://e.org/a]]").contains("href=\"http://e.org/a\""));
    assertTrue(svg("object o", "url of o is [[http://e.org/o]]").contains("href=\"http://e.org/o\""));
    // a name that is no entity is ignored
    assertEquals(0, count(svg("class A", "url of Nobody is [[http://e.org/x]]"), "<a "));
  }

  @Test
  void anUpLinkTakesTwoNumbersAndSwapsItsEnds() {
    assertTrue(svg("class A", "class B", "A -up-> B").contains(link(2, 1, "dependency", 4)));
  }

  @Test
  void clustersComeFirstThenNodesThenLinks() {
    String s = svg("package p {", "class A", "}", "package q {", "class B", "}", "A --> B", "note \"n\" as N");
    int p = s.indexOf("class=\"cluster\" data-qualified-name=\"p\" id=\"ent0001\"");
    int q = s.indexOf("class=\"cluster\" data-qualified-name=\"q\" id=\"ent0003\"");
    int n = s.indexOf("data-qualified-name=\"N\" id=\"ent0006\"");
    int a = s.indexOf("data-qualified-name=\"p.A\" id=\"ent0002\"");
    int b = s.indexOf("data-qualified-name=\"q.B\" id=\"ent0004\"");
    int l = s.indexOf(link(2, 4, "dependency", 5));
    assertTrue(p >= 0 && p < q && q < n && n < a && a < b && b < l, s);
  }

  @Test
  void anAssociationClassHangsFromAPointWithThreeLinks() {
    String s = svg("class A", "class B", "class C", "A -- B", "(A, B) .. C");
    assertTrue(s.contains(link(1, 6, "association", 7)), s);
    assertTrue(s.contains(link(6, 2, "association", 8)), s);
    assertTrue(s.contains(link(6, 3, "association", 9)), s);
    assertEquals(3, count(s, "class=\"link\""), s);
  }

  @Test
  void aNoteOnAMemberIsDrawnLooseOutsideAnyGroup() {
    String s = svg("class A {", "  +field", "}", "note right of A::field", "  hi", "end note");
    assertEquals(1, count(s, "class=\"entity\""), s);
    int end = s.indexOf("</g>\n</g>", s.indexOf("class=\"entity\""));
    int note = s.indexOf("fill=\"#FEFFDD\"");
    assertTrue(note > end, s);
    assertTrue(s.contains(">hi</text>"), s);
  }

  @Test
  void handwrittenAddsTheDeprecationBanner() {
    String s = svg("skinparam handwritten true", "class A");
    assertTrue(s.contains("fill=\"#FFC\" style=\"stroke:#FD8;stroke-width:3;\""), s);
    assertTrue(s.contains("font-family=\"monospace\">Use\u00A0a\u00A0'!option\u00A0handwritten\u00A0true'\u00A0line"), s);
  }

  @Test
  void outputIsDeterministic() {
    String[] src = { "package p {", "class A {", "  +x : int", "}", "}", "class B", "A \"1\" *-- \"many\" B : has",
        "note left of B : n" };
    assertEquals(svg(src), svg(src));
  }

  @Test
  void aSingletonPackageFollowsTheRootsOnTheAttachmentRow() {
    for (String[] extra : new String[][] { {}, {"A -d[hidden]-> C"} }) {
      String s = attachment(true, extra);
      assertRow(s, "A", "B", "D", "P.C");
      assertEquals(3, count(s, "class=\"link\""), s);
    }
  }

  @Test
  void aFlatHintFromAMemberKeepsTheSingletonPackageAfterTheRoots() {
    String s = svg("hide circle", "hide members", "class A", "class B", "package P {\nclass C\n}", "class D",
        "C -r-> A", "A -r-> B", "B -r-> D");
    assertRow(s, "A", "B", "D", "P.C");
  }

  @Test
  void theAttachmentPreferenceLeavesAllRootAndMultiRowOrdersAlone() {
    assertRow(attachment(false, "A -d[hidden]-> C"), "A", "C", "B", "D");
    String s = attachment(true, "A -d[hidden]-> C", "A --> W", "C --> X", "B --> Y", "D --> Z",
        "W -r[hidden]-> X", "X -r[hidden]-> Y", "Y -r[hidden]-> Z");
    assertRow(s, "A", "P.C", "B", "D");
    assertRow(s, "W", "X", "Y", "Z");
    assertTrue(topLeft(s, "A")[1] < topLeft(s, "W")[1], s);
  }

  @Test
  void aFlatPackageLinkCannotReverseADirectedMemberLink() {
    String s = svg("class A", "package P {\nclass C\n}", "A -r-> P", "C -d-> A");
    assertTrue(topLeft(s, "P.C")[1] < topLeft(s, "A")[1], s);
  }

  @Test
  void aFlatLinkCannotReverseADirectedLinkFromAnotherMemberOfTheSameRow() {
    String s = svg("class A", "package P {\nclass C\nclass D\nC -r[hidden]-> D\n}",
        "A -r-> C", "D -d-> A");
    assertRow(s, "P.C", "P.D");
    assertTrue(topLeft(s, "P.D")[1] < topLeft(s, "A")[1], s);
  }

  private static String attachment(boolean packaged, String... extra) {
    String[] declarations = { "hide circle", "hide members", "class A", "class B",
        packaged ? "package P {\nclass C\n}" : "class C", "class D" };
    return svg(Stream.of(declarations, ATTACHMENT_LINKS, extra).flatMap(Arrays::stream).toArray(String[]::new));
  }

  private static void assertRow(String svg, String... names) {
    double[] previous = topLeft(svg, names[0]);
    for (int i = 1; i < names.length; i++) {
      double[] current = topLeft(svg, names[i]);
      assertEquals(previous[1], current[1], 1e-3, names[i]);
      assertTrue(previous[0] < current[0], names[i - 1] + " must precede " + names[i]);
      previous = current;
    }
  }

  private static double[] topLeft(String svg, String name) {
    var box = Pattern.compile("data-qualified-name=\"" + Pattern.quote(name)
        + "\"[^>]*>\\s*<rect x=\"([0-9.]+)\" y=\"([0-9.]+)\"").matcher(svg);
    assertTrue(box.find(), name);
    return new double[] {Double.parseDouble(box.group(1)), Double.parseDouble(box.group(2))};
  }
}
