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
package org.hl7.fhir.uml.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.hl7.fhir.uml.text.BuiltInTextMeasurer;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.junit.jupiter.api.Test;

/** The corpus report mode switch of {@link FontMetricsMode}: off by default, a separate output directory when on. */
class FontMetricsModeTest {

  @Test
  void selectsOutputAndMeasurer() {
    String before = System.getProperty(FontMetricsMode.PROPERTY);
    Path out = Path.of("target", "conformance");
    try {
      System.clearProperty(FontMetricsMode.PROPERTY);
      assertFalse(FontMetricsMode.builtIn());
      assertEquals(out, FontMetricsMode.corpusOut(out));
      assertTrue(FontMetricsMode.corpusMeasurer() instanceof JdkTextMeasurer);
      System.setProperty(FontMetricsMode.PROPERTY, "true");
      assertTrue(FontMetricsMode.builtIn());
      // a subdirectory: merge_scorecards.py reads target/conformance/scorecard-corpus*.json without recursing
      assertEquals(out.resolve("built-in-font-metrics"), FontMetricsMode.corpusOut(out));
      assertSame(BuiltInTextMeasurer.instance(), FontMetricsMode.corpusMeasurer());
    } finally {
      if (before == null) {
        System.clearProperty(FontMetricsMode.PROPERTY);
      } else {
        System.setProperty(FontMetricsMode.PROPERTY, before);
      }
    }
  }
}
