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
package org.hl7.fhir.uml.graph.description;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.regex.Pattern;
import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderResult;
import org.hl7.fhir.uml.UmlRenderer;
import org.junit.jupiter.api.Test;

/** The description renderer through the public API: typing, numbering and DOM order. */
class DescriptionRendererTest {

  private static final UmlRenderer R = UmlRenderer.builder().build();

  private static String svg(String... lines) {
    RenderResult r = R.render(RenderRequest.of("@startuml\n" + String.join("\n", lines) + "\n@enduml\n"));
    assertTrue(r.issues().isEmpty(), r.issues().toString());
    assertEquals(1, r.images().size());
    return r.images().get(0).svg();
  }

  @Test
  void componentDiagramIsTypedDescriptionAndNumbered() {
    String s = svg("component A", "component B", "A --> B : uses");
    assertTrue(s.contains("data-diagram-type=\"DESCRIPTION\""), s);
    assertTrue(s.contains("id=\"ent0001\""), s);
    assertTrue(s.contains("id=\"ent0002\""), s);
    assertTrue(s.contains("id=\"lnk"), s);
    assertTrue(s.contains(">uses<"), s);
  }

  @Test
  void containerIsDrawnBeforeItsMembers() {
    String s = svg("node N {", "  agent X", "}");
    assertTrue(s.indexOf("class=\"cluster\"") < s.indexOf("class=\"entity\""), s);
  }

  @Test
  void aNoteIsInsideAContainerOnlyWhenWrittenInsideItsBlock() { // graph-layout.md 20.4, R-N1 (LAY-53)
    String outside = svg("package P {", "  component A", "}", "note left of A", "  text", "end note");
    assertTrue(outside.contains("data-qualified-name=\"GMN"), outside);
    assertTrue(!outside.contains("data-qualified-name=\"P.GMN"), outside);
    String inside = svg("package P {", "  component A", "  note left of A", "    text", "  end note", "}");
    assertTrue(inside.contains("data-qualified-name=\"P.GMN"), inside);
  }

  @Test
  void aRepairedRouteCanStayWithinTheWidthReservedForTheNodes() {
    // Reduced from the fan-out shape in the stored gfe_coordination case (decision 1379).
    String s = svg("left to right direction", "scale 256 width", "agent requestBundle",
        "Base <|-- Derived", "requestBundle --> pctpractitioner: uses role",
        "requestBundle --> uscorepractitionerrole: uses role",
        "requestBundle --> pctmedicationrequest: provides information",
        "requestBundle --> pctdevicerequest: provides information",
        "requestBundle --> nutritionOrder: provides information",
        "requestBundle --> visionprescription: provides information",
        "requestBundle --> documentreference: returns document");
    var rootWidth = Pattern.compile("^<svg[^>]* width=\"([\\d.]+)px\"").matcher(s);
    assertTrue(rootWidth.find(), s);
    double width = Double.parseDouble(rootWidth.group(1));
    assertTrue(width >= 256 && width < 258, "scaled width was " + width);
  }
}
