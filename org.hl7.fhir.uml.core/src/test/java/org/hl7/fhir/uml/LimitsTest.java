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
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;

import org.junit.jupiter.api.Test;

class LimitsTest {

  @Test
  void defaultsMatchThePublishersIncludeDepth() {
    assertEquals(20, Limits.defaults().maxIncludeDepth());
  }

  @Test
  void withMethodsDoNotChangeTheOriginal() {
    Limits d = Limits.defaults();
    Limits c = d.withMaxElements(5).withLayoutBudget(Duration.ofSeconds(1)).withMaxExpandedLines(9)
        .withMaxSourceChars(7).withMaxIncludeDepth(2);
    assertEquals(5, c.maxElements());
    assertEquals(Duration.ofSeconds(1), c.layoutBudget());
    assertEquals(9, c.maxExpandedLines());
    assertEquals(7, c.maxSourceChars());
    assertEquals(2, c.maxIncludeDepth());
    assertEquals(20_000, d.maxElements());
  }

  @Test
  void macroLimitsHaveDefaultsAndKeepTheOtherValues() {
    Limits d = Limits.defaults();
    assertEquals(64, d.maxMacroDepth());
    assertEquals(1_000_000, d.maxMacroSteps());
    assertEquals(4 << 20, d.maxExpandedChars());
    Limits c = d.withMaxMacroDepth(3).withMaxMacroSteps(10).withMaxElements(5).withMaxExpandedChars(77);
    assertEquals(3, c.maxMacroDepth());
    assertEquals(10, c.maxMacroSteps());
    assertEquals(77, c.maxExpandedChars());
    assertEquals(10, c.withMaxSourceChars(9).maxMacroSteps());
    assertEquals(77, c.withMaxSourceChars(9).maxExpandedChars());
    assertEquals(5, c.maxElements());
    assertEquals(d.maxOutputChars(), c.maxOutputChars());
    assertThrows(IllegalArgumentException.class, () -> d.withMaxMacroDepth(0));
    assertThrows(IllegalArgumentException.class, () -> d.withMaxMacroSteps(-1));
    assertThrows(IllegalArgumentException.class, () -> d.withMaxExpandedChars(0));
  }

  /**
   * The class and object id limit is a field of its own (decision 1416): 4 Mi characters by default, kept by the other
   * {@code with} methods, and independent of the expanded text limit it used to share.
   */
  @Test
  void theIdLimitIsItsOwnField() {
    Limits d = Limits.defaults();
    assertEquals(4 << 20, d.maxIdChars());
    Limits c = d.withMaxIdChars(99);
    assertEquals(99, c.maxIdChars());
    assertEquals(d.maxExpandedChars(), c.maxExpandedChars());
    assertEquals(4 << 20, d.maxIdChars());
    assertEquals(99, c.withMaxSourceChars(9).withMaxExpandedLines(9).withMaxIncludeDepth(9).withMaxElements(9)
        .withLayoutBudget(Duration.ofSeconds(9)).withMaxNestingDepth(9).withMaxOutputChars(9).withMaxMacroDepth(9)
        .withMaxMacroSteps(9).withMaxExpandedChars(9).maxIdChars());
    assertEquals(4 << 20, d.withMaxExpandedChars(77).maxIdChars());
    assertEquals(77, d.withMaxExpandedChars(77).withMaxIdChars(5).maxExpandedChars());
    assertThrows(IllegalArgumentException.class, () -> d.withMaxIdChars(0));
    assertThrows(IllegalArgumentException.class, () -> d.withMaxIdChars(-1));
  }

  @Test
  void nonPositiveValuesAreRejected() {
    assertThrows(IllegalArgumentException.class, () -> Limits.defaults().withMaxElements(0));
    assertThrows(IllegalArgumentException.class, () -> Limits.defaults().withLayoutBudget(Duration.ZERO));
  }

  @Test
  void issueNormalisesItsFields() {
    Issue i = new Issue(Issue.Severity.WARNING, null, -4, "m");
    assertEquals("", i.file());
    assertEquals(0, i.line());
  }
}
