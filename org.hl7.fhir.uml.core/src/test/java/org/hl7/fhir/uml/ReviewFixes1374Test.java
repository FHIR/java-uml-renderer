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

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Review fixes, round D (decision 1374): the deadlines of the core library. */
class ReviewFixes1374Test {

  private static String firstError(RenderResult r) {
    return r.issues().stream().filter(Issue::isError).map(Issue::message).findFirst().orElse("(no error)");
  }

  /**
   * F3: a block the activity parser rejects (a class body holds a swimlane-like line) that the class parser accepts is
   * drawn by the class fallback. Its 40,000 links make the class parse quadratic; one absolute deadline runs through
   * the fallback's parsing and routing, so a 300 ms budget ends the block with the budget error near the budget
   * (about 28 s before).
   */
  @Test
  void theClassFallbackOfARejectedActivityKeepsTheBlockDeadline() {
    StringBuilder b = new StringBuilder("@startuml\nclass C0 {\n|x|\n}\n");
    for (int i = 0; i < 40_000; i++) {
      b.append("\"A\" -right-> \"B").append(i).append("\"\n");
    }
    b.append("@enduml\n");
    Limits lim = Limits.defaults().withMaxElements(1_000_000).withMaxSourceChars(8 << 20)
        .withLayoutBudget(Duration.ofMillis(300));
    long t0 = System.nanoTime();
    RenderResult r = UmlRenderer.builder().limits(lim).build().render(RenderRequest.of(b.toString()).sourceName("f.puml"));
    long ms = (System.nanoTime() - t0) / 1_000_000;
    assertEquals("The layout time budget was exceeded", firstError(r));
    assertTrue(r.images().isEmpty());
    assertTrue(ms < 3_000, "took " + ms + " ms");
  }

  /** F3: a small rejected activity still gets its class fallback when the budget allows it. */
  @Test
  void theClassFallbackStillDrawsWithinTheBudget() {
    RenderResult r = UmlRenderer.builder().build()
        .render(RenderRequest.of("@startuml\nclass C0 {\n|x|\n}\nC0 --> C1\n@enduml\n").sourceName("f.puml"));
    assertEquals("(no error)", firstError(r));
    assertEquals(1, r.images().size());
  }

  /**
   * F3 (nit): a rejected activity whose class fallback is skipped because no time is left reports the budget error as
   * well as its own parse errors.
   */
  @Test
  void aSkippedFallbackReportsTheBudget() {
    Issue parse = Issue.error("f.puml", 3, "Syntax Error?");
    List<Issue> out = UmlRenderer.skippedFallbackIssues(List.of(parse), "f.puml", 1);
    assertEquals(List.of("Syntax Error?", "The layout time budget was exceeded"),
        out.stream().map(Issue::message).toList());
  }
}
