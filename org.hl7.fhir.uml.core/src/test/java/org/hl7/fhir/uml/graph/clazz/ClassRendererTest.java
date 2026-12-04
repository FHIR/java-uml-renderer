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

import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderResult;
import org.hl7.fhir.uml.UmlRenderer;
import org.junit.jupiter.api.Test;

/** The class renderer through the public API: numbering, markers, DOM order and the rules of decision 0701. */
class ClassRendererTest {

  private static final UmlRenderer R = UmlRenderer.builder().build();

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
    assertTrue(s.contains("font-family=\"monospace\">'skinparam\u00A0handwritten'\u00A0is\u00A0deprecated"), s);
  }

  @Test
  void outputIsDeterministic() {
    String[] src = { "package p {", "class A {", "  +x : int", "}", "}", "class B", "A \"1\" *-- \"many\" B : has",
        "note left of B : n" };
    assertEquals(svg(src), svg(src));
  }
}
