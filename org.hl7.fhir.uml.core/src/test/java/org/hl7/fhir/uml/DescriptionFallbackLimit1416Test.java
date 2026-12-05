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

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Owner decision 1414 item 3 (decision 1416): when the description parser rejects a block and the class parser then
 * fails on a size limit, the size-limit failure is reported, not the description's error, as on the activity fallback.
 * Decision 1411 made it so (ClassIndexBound1411Test covers the names limit); these blocks add the parts limit and the
 * nesting limit. The description parser rejects each of them at its last line.
 */
class DescriptionFallbackLimit1416Test {

  private static RenderResult render(String body, Limits lim) {
    return UmlRenderer.builder().limits(lim).build()
        .render(RenderRequest.of("@startuml\n" + body + "@enduml\n").sourceName("f.puml"));
  }

  /** A dotted name of {@code n} parts. */
  private static String parts(int n) {
    return "a.".repeat(n - 1) + "a";
  }

  private static void assertOnly(RenderResult r, Issue issue) {
    assertTrue(r.images().isEmpty(), "an image came back");
    assertEquals(List.of(issue), r.issues());
  }

  /**
   * A package named by 101 dot-separated parts, then a line the description parser rejects: the description's
   * {@code Syntax Error?} at line 5 within the limits, the class parser's parts limit at the package line with 800
   * characters of ids (100 parts).
   */
  @Test
  void thePartsLimitWins() {
    String body = "package \"" + parts(101) + "\" {\ninterface C\n}\nrectangle {{ nonsense\n";
    assertOnly(render(body, Limits.defaults()), Issue.error("f.puml", 5, "Syntax Error?"));
    assertOnly(render(body, Limits.defaults().withMaxIdChars(800)),
        Issue.error("f.puml", 2, "The names in the diagram have more than 100 dot-separated parts"));
  }

  /**
   * An interface named by 101 dot-separated parts sits in 100 packages: the class parser's nesting limit (100 by
   * default) at its line, not the description's {@code Syntax Error?} at line 3, which a deeper limit lets through.
   */
  @Test
  void theNestingLimitWins() {
    String body = "interface \"" + parts(101) + "\"\nrectangle {{ nonsense\n";
    assertOnly(render(body, Limits.defaults()),
        Issue.error("f.puml", 2, "The diagram is nested too deeply (more than 100 levels)"));
    assertOnly(render(body, Limits.defaults().withMaxNestingDepth(200)), Issue.error("f.puml", 3, "Syntax Error?"));
  }
}
