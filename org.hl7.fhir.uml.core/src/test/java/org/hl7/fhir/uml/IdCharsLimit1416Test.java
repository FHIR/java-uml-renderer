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
 * Decision 1416: the class and object id limit is {@link Limits#maxIdChars()}, no longer
 * {@link Limits#maxExpandedChars()}. Lowering or raising either one leaves the other's check as it is, for the ids'
 * characters and for their dot-separated parts ({@code maxIdChars / 8}).
 */
class IdCharsLimit1416Test {

  private static RenderResult render(String body, Limits lim) {
    return UmlRenderer.builder().limits(lim).build()
        .render(RenderRequest.of("@startuml\n" + body + "@enduml\n").sourceName("f.puml"));
  }

  /** A 90-character package of seven classes: about 160 characters of text, about 700 characters of ids. */
  private static String longPackage(String keyword) {
    StringBuilder b = new StringBuilder("package \"" + "p".repeat(90) + "\" {\n");
    for (int i = 0; i < 7; i++) {
      b.append(keyword).append(" C").append(i).append('\n');
    }
    return b.append("}\n").toString();
  }

  private static String parts(int n) {
    return "a.".repeat(n - 1) + "a";
  }

  /** A low text limit no longer lowers the id limit: the diagram fits in 512 characters of text and draws. */
  @Test
  void aLowTextLimitLeavesTheIdLimitAlone() {
    for (String keyword : List.of("class", "object")) {
      RenderResult r = render(longPackage(keyword), Limits.defaults().withMaxExpandedChars(512));
      assertEquals(List.of(), r.issues(), keyword);
      assertEquals(1, r.images().size(), keyword);
    }
  }

  /** A high text limit no longer raises the id limit: with 512 characters of ids the seventh element is the error. */
  @Test
  void aHighTextLimitLeavesALowIdLimitInForce() {
    Limits lim = Limits.defaults().withMaxExpandedChars(8 << 20).withMaxIdChars(512);
    for (String keyword : List.of("class", "object")) {
      RenderResult r = render(longPackage(keyword), lim);
      assertTrue(r.images().isEmpty(), "an image came back");
      assertEquals(List.of(Issue.error("f.puml", 7, "The names in the diagram add up to more than 512 characters")),
          r.issues(), keyword);
    }
  }

  /** The parts bound follows the id limit too: 800 characters of text leave the 524,288 parts of the default. */
  @Test
  void thePartsBoundFollowsTheIdLimit() {
    for (String keyword : List.of("class", "object")) {
      String body = "set separator none\n" + keyword + " \"" + parts(101) + "\"\n";
      RenderResult ok = render(body, Limits.defaults().withMaxExpandedChars(800));
      assertEquals(List.of(), ok.issues(), keyword);
      assertEquals(1, ok.images().size(), keyword);
      RenderResult over = render(body, Limits.defaults().withMaxIdChars(800));
      assertTrue(over.images().isEmpty(), "an image came back");
      assertEquals(List.of(Issue.error("f.puml", 3, "The names in the diagram have more than 100 dot-separated parts")),
          over.issues(), keyword);
    }
  }
}
