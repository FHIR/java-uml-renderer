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

/** New-syntax activity diagrams through the public entry point (WP-2.5, WP-2.6). */
class ActivityRenderTest {

  private static final UmlRenderer R = UmlRenderer.builder().build();

  private static RenderResult render(String body) {
    return R.render(RenderRequest.of("@startuml\n" + body + "\n@enduml\n").sourceName("a.puml"));
  }

  @Test
  void simpleFlowRenders() {
    RenderResult r = render("start\n:Hello;\nif (ok?) then (yes)\n:A;\nelse (no)\n:B;\nendif\nstop");
    assertFalse(r.hasErrors(), r.issues().toString());
    assertEquals(1, r.images().size());
    String svg = r.images().get(0).svg();
    assertTrue(svg.contains("Hello") && svg.contains("ok?"), svg);
  }

  @Test
  void loopsForksAndPartitionsRender() {
    RenderResult r = render("partition P {\nwhile (more?) is (yes)\n:work;\nendwhile (no)\n}\n"
        + "fork\n:a;\nfork again\n:b;\nend fork\nrepeat\n:x;\nrepeat while (again?)\nstop");
    assertFalse(r.hasErrors(), r.issues().toString());
    assertEquals(1, r.images().size());
  }

  @Test
  void swimlanesRender() {
    RenderResult r = render("|A|\nstart\n:one;\n|B|\n:two;\nstop");
    assertFalse(r.hasErrors(), r.issues().toString());
    assertTrue(r.images().get(0).svg().contains("two"));
  }

  @Test
  void unmatchedEndifIsAnError() {
    RenderResult r = render("start\nendif\nstop");
    assertTrue(r.hasErrors());
    assertTrue(r.images().isEmpty());
  }

  @Test
  void sequenceStillWorks() {
    RenderResult r = render("Alice -> Bob : hi");
    assertFalse(r.hasErrors(), r.issues().toString());
    assertEquals(1, r.images().size());
  }

  @Test
  void garbageNeverThrows() {
    RenderResult r = render("if (\nwhile\nfork again\n:unterminated\nnote left\n|\n(");
    assertTrue(r.images().size() <= 1);
  }
}
