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
package org.hl7.fhir.uml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The renderer hands state and legacy activity blocks to their parsers and drawers (decisions 0902, 0910, 0911). */
class GraphDispatchTest {

  private static RenderResult render(String body) {
    return UmlRenderer.builder().build().render(RenderRequest.of("@startuml\n" + body + "\n@enduml\n").sourceName("d.puml"));
  }

  @Test
  void stateDiagramsAreDrawn() {
    RenderResult r = render("[*] --> A\nA --> [*]");
    assertEquals(1, r.images().size());
    assertTrue(r.issues().isEmpty(), r.issues().toString());
    assertTrue(r.images().get(0).svg().contains("data-diagram-type=\"STATE\""));
  }

  @Test
  void stateErrorsAreReportedOnTheirLine() {
    RenderResult r = render("state A\nstate \"\"");
    assertEquals(1, r.issues().size());
    assertEquals(3, r.issues().get(0).line());
  }

  @Test
  void legacyActivityDiagramsAreDrawn() {
    RenderResult r = render("(*) --> \"A\"\n\"A\" --> (*)");
    assertEquals(1, r.images().size());
    assertTrue(r.issues().isEmpty(), r.issues().toString());
    assertTrue(r.images().get(0).svg().contains("data-diagram-type=\"ACTIVITY\""));
  }

  @Test
  void theQuotedArrowPlaceholderStillDraws() {
    RenderResult r = render("\"A\" -[#red]r->[label] \"B\"");
    assertEquals(1, r.images().size());
    assertTrue(r.issues().isEmpty(), r.issues().toString());
  }
}
