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

import java.nio.file.Path;
import org.hl7.fhir.uml.text.BuiltInTextMeasurer;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * The corpus report mode of the built-in font metrics (WP-7.4, docs/spec/font-metrics.md section 6, decision 1396).
 * With {@code -Dconformance.builtInFontMetrics=true} and {@code UML_CORPUS_DIR} set, every corpus run renders with the
 * built-in tables: the request option where a suite uses {@code UmlRenderer}, the same
 * {@link BuiltInTextMeasurer} where it calls a family renderer directly. Its work files, scorecards and output digest
 * manifests ({@code fontMetrics: builtin}, compared across hosts by {@code tools/corpus/compare_hosts.py}, decision
 * 1397) go to {@code target/conformance/built-in-font-metrics/} ({@link #corpusOut}, used by the JUnit corpus tests
 * and by every suite's standalone {@code main}), which {@code tools/corpus/merge_scorecards.py} never reads, and the
 * corpus floors and the ratchet, which hold JDK measurements, are not applied: the run is a diagnostic. Feature cases,
 * snapshots and every other test keep the JDK measurer.
 */
final class FontMetricsMode {

  /** The system property that selects the mode. */
  static final String PROPERTY = "conformance.builtInFontMetrics";

  /** The subdirectory of the conformance output the mode writes to. */
  static final String DIRECTORY = "built-in-font-metrics";

  private FontMetricsMode() {
  }

  /** True when the corpus runs measure with the built-in tables. */
  static boolean builtIn() {
    return Boolean.getBoolean(PROPERTY);
  }

  /** Where a corpus run writes its work files and scorecard. */
  static Path corpusOut(Path out) {
    return builtIn() ? out.resolve(DIRECTORY) : out;
  }

  /** Feature renders and their snapshots keep JDK metrics in both corpus modes. */
  static TextMeasurer featureMeasurer() {
    return new JdkTextMeasurer();
  }

  /** The measurer of a corpus run that calls a family renderer directly. */
  static TextMeasurer corpusMeasurer() {
    return builtIn() ? BuiltInTextMeasurer.instance() : featureMeasurer();
  }

  /** Prints the totals of a built-in corpus run; true when the caller skips its JDK-mode floors and ratchet. */
  static boolean reportOnly(String suite, org.hl7.fhir.uml.conformance.compare.SuiteRunner.Run run) {
    if (!builtIn()) {
      return false;
    }
    System.out.println(suite + " corpus (built-in font metrics, diagnostic): " + run.scorecard().totals());
    return true;
  }
}
