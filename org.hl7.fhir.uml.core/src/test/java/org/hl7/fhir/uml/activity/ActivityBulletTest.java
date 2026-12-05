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
import org.hl7.fhir.uml.text.FontGeometryEvidence;
import org.junit.jupiter.api.Test;

/** Bullet actions: a line starting with {@code *} is an action (spec activity 21, decision 1377; ACT-01-bullet-actions). */
class ActivityBulletTest {

  private static final UmlRenderer R = UmlRenderer.builder().build();

  private static RenderResult render(String body) {
    return R.render(RenderRequest.of("@startuml\n" + body + "\n@enduml\n").sourceName("a.puml"));
  }

  private static String svg(String body) {
    RenderResult r = render(body);
    assertFalse(r.hasErrors(), r.issues().toString());
    assertEquals(1, r.images().size());
    return r.images().get(0).svg();
  }

  @Test
  void aStarLineIsAnActionAndFurtherStarsAreACreoleBullet() {
    String s = svg("* a\n** b");
    assertTrue(s.contains("data-diagram-type=\"ACTIVITY\""), s);
    // one-two: the plain action a, then b as a level 1 bullet item (box textW + 32, dot 15.5 right of the box)
    assertTrue(FontGeometryEvidence.contains(s, "<rect x=\"22.463\" y=\"16\" width=\"26.627\" height=\"34.133\""), s);
    assertTrue(s.contains("<rect x=\"16\" y=\"70.133\" width=\"39.553\" height=\"34.133\""), s);
    // the oracle's dot is at 86.766; the shared Creole bullet sits 0.002 higher
    assertTrue(s.contains("<ellipse cx=\"31.5\" cy=\"86.764\" rx=\"2.5\" ry=\"2.5\""), s);
    assertTrue(s.contains("width=\"75px\" height=\"124px\""), s);
  }

  @Test
  void bulletActionsMixWithOtherStatementsAndIndentationIsIgnored() {
    assertEquals(svg("* a\n** b"), svg("* a\n  ** b"));
    assertEquals(svg("* a\n** b"), svg("*a\n**b"));
    String s = svg("start\n* a\n:x;\nstop");
    assertTrue(s.contains(">a<") && s.contains(">x<"), s);
  }

  @Test
  void hashLinesAreStillASyntaxError() {
    RenderResult r = render("# a\n## b");
    assertTrue(r.hasErrors(), r.toString());
  }

  @Test
  void bulletsInsideAMultiLineNoteDoNotMakeAnActivityDiagram() {
    String s = svg("Alice -> Bob : hi\nnote left of Alice\n* one\n** two\nend note");
    assertFalse(s.contains("data-diagram-type=\"ACTIVITY\""), s);
    assertTrue(s.contains("data-diagram-type=\"SEQUENCE\""), s);
  }

  @Test
  void starMembersOfAnObjectBodyDoNotMakeAnActivityDiagram() {
    // corpus ch-emed repeated-dispense: "* Initial dispense" is a member line of the object
    String s = svg("object \"P\" as p {\n  * Initial dispense\n}");
    assertFalse(s.contains("data-diagram-type=\"ACTIVITY\""), s);
  }
}
