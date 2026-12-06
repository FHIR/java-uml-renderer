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

package org.hl7.fhir.uml.conformance.compare;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Tier thresholds. Defaults are the starting values of plan section 5; see
 * docs/decisions/0003-comparator-tolerances.md for the calibration and the proposed final numbers.
 */
public record Tolerances(
    double canvasRule,
    double positionPx,
    double orderPx,
    double areaMin,
    double areaMax,
    double overlapPx,
    double rankPx,
    double textSize,
    double t3Pass,
    boolean requireMarkers) {

  public Tolerances {
    requireT3Pass(t3Pass);
  }

  /**
   * The T3 pass threshold is a similarity: a finite number in (0, 1] (decision 1428). Anything else is refused here,
   * by {@link Scorecard} and by {@code require_t3_pass} in {@code merge_scorecards.py}.
   */
  public static double requireT3Pass(double t3Pass) {
    if (!validT3Pass(t3Pass)) {
      throw new IllegalArgumentException("T3 pass threshold must be a finite number in (0, 1]: " + t3Pass);
    }
    return t3Pass;
  }

  static boolean validT3Pass(double t3Pass) {
    return Double.isFinite(t3Pass) && t3Pass > 0 && t3Pass <= 1;
  }

  public static Tolerances defaults() {
    // rankPx 6 (was 2): graph same rank as in GraphInvariants.SAME_RANK, decision 0003 revision of 2026-12-02
    return new Tolerances(0.02, 2.0, 2.0, 0.6, 1.6, 1.0, 6.0, 0.1, 0.90, true);
  }

  /** Overrides the defaults with values from a properties file (keys are the record component names). */
  public static Tolerances load(Path file) throws IOException {
    Properties p = new Properties();
    try (InputStream in = Files.newInputStream(file)) {
      p.load(in);
    }
    Tolerances d = defaults();
    return new Tolerances(
        get(p, "canvasRule", d.canvasRule),
        get(p, "positionPx", d.positionPx),
        get(p, "orderPx", d.orderPx),
        get(p, "areaMin", d.areaMin),
        get(p, "areaMax", d.areaMax),
        get(p, "overlapPx", d.overlapPx),
        get(p, "rankPx", d.rankPx),
        get(p, "textSize", d.textSize),
        get(p, "t3Pass", d.t3Pass),
        Boolean.parseBoolean(p.getProperty("requireMarkers", String.valueOf(d.requireMarkers))));
  }

  private static double get(Properties p, String k, double d) {
    String v = p.getProperty(k);
    return v == null ? d : Double.parseDouble(v.trim());
  }
}
