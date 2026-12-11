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
package org.hl7.fhir.uml.graph.oldactivity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.hl7.fhir.uml.RenderRequest;
import org.hl7.fhir.uml.RenderResult;
import org.hl7.fhir.uml.UmlRenderer;
import org.hl7.fhir.uml.graph.FlatFanSvg;
import org.junit.jupiter.api.Test;

/** The legacy activity renderer through the public API: numbering, markers and the rules of decision 0911. */
class OldActivityRendererTest {

  private static final UmlRenderer R = UmlRenderer.builder().build();

  private static String svg(String... lines) {
    RenderResult r = R.render(RenderRequest.of("@startuml\n" + String.join("\n", lines) + "\n@enduml\n"));
    assertTrue(r.issues().isEmpty(), r.issues().toString());
    assertEquals(1, r.images().size());
    return r.images().get(0).svg();
  }

  private static String link(int from, int to, int id) {
    return String.format("data-entity-1=\"ent%04d\" data-entity-2=\"ent%04d\" data-link-type=\"dependency\" id=\"lnk%d\"", from, to, id);
  }

  @Test
  void entitiesAndLinksShareOneCounter() {
    String s = svg("(*) --> \"First\"", "\"First\" --> (*)");
    assertTrue(s.contains("data-qualified-name=\"start\" id=\"ent0001\""), s);
    assertTrue(s.contains(link(1, 2, 3)), s);
    assertTrue(s.contains("data-qualified-name=\"end\" id=\"ent0004\""), s);
    assertTrue(s.contains("data-diagram-type=\"ACTIVITY\""), s);
  }

  @Test
  void anActivityHasNoGroup() {
    String s = svg("(*) --> \"First\"");
    assertFalse(s.contains("data-qualified-name=\"First\""), s);
    assertTrue(s.contains("rx=\"12.5\""), s);
  }

  @Test
  void flatActivityLinksStartAtTheirMarkedOrigins() throws Exception {
    var fan = new FlatFanSvg(svg("\"A\" -right-> \"B\"", "\"B\" -left-> \"A\"", "\"B\" --> (*)"));
    fan.assertOppositeHeads(fan.rect(0), fan.rect(1), "ent0001", "ent0002");
  }

  @Test
  void aDecisionTakesTwoNumbers() {
    String s = svg("(*) --> \"S\"", "if \"c?\" then", "--> \"A\"", "else", "--> \"B\"", "endif");
    assertTrue(s.contains("data-qualified-name=\".4\" id=\"ent0005\""), s);
    assertTrue(s.contains(link(2, 5, 6)), s);
  }

  @Test
  void aPartitionIsAClusterAndOwnsItsStart() {
    String s = svg("partition P {", "(*) --> \"A\"", "}", "\"A\" --> (*)");
    assertTrue(s.contains("class=\"cluster\" data-qualified-name=\"P\" id=\"ent0001\""), s);
    assertTrue(s.contains("data-qualified-name=\"P.start\""), s);
  }
}
