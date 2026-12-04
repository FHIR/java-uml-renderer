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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.hl7.fhir.uml.model.CommonCommandParser;
import org.junit.jupiter.api.Test;

/**
 * Core review fixes of decision 1367 that show at the renderer: the {@code scale -3} dispatch, sequence bound notes,
 * port drawing and the legacy activity layout. The time bounds are generous: they catch a quadratic algorithm, not a
 * slow machine.
 */
class ReviewFixes1367Test {

  private static final UmlRenderer R = UmlRenderer.builder().build();

  private static RenderResult render(String body) {
    return R.render(RenderRequest.of("@startuml\n" + body + "\n@enduml\n").sourceName("r1367.puml"));
  }

  private static String firstError(RenderResult r) {
    return r.issues().stream().filter(Issue::isError).map(Issue::message).findFirst().orElse("(no error)");
  }

  private static String svg(String body) {
    RenderResult r = render(body);
    assertFalse(r.hasErrors(), firstError(r));
    return r.images().get(0).svg();
  }

  /** Runs {@code body} and fails when it takes longer than {@code seconds}. */
  private static <T> T within(int seconds, java.util.function.Supplier<T> body) {
    long t0 = System.nanoTime();
    T v = body.get();
    long ms = (System.nanoTime() - t0) / 1_000_000;
    assertTrue(ms < seconds * 1000L, "took " + ms + " ms");
    return v;
  }

  // ------------------------------------------------------------------------------------------- 5: scale -> Bob

  @Test
  void aMessageFromAParticipantCalledScaleStaysASequenceMessage() {
    String s = svg("scale -> Bob\nactivate Bob\nBob --> scale : ok");
    // a sequence diagram: lifelines (dashed) for both participants, no class box
    assertTrue(s.contains(">scale<") && s.contains(">Bob<"), s);
    assertTrue(s.contains("stroke-dasharray"), s);
    assertFalse(CommonCommandParser.isScaleLinkFirst("scale -> Bob"));
    assertFalse(CommonCommandParser.isScaleLinkFirst("scale --> Bob"));
    assertFalse(CommonCommandParser.isScaleLinkFirst("scale -[#red]> Bob"));
    assertTrue(CommonCommandParser.isScaleLinkFirst("scale -3"));
    assertTrue(CommonCommandParser.isScaleLinkFirst("scale - 3"));
  }

  @Test
  void scaleMinusThreeStillMakesTheSequenceBlockAClassDiagram() {
    String s = svg("scale -3\nA -> B : hello");
    assertFalse(s.contains("stroke-dasharray"), s);
  }
}
