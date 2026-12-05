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
package org.hl7.fhir.uml.text;

/**
 * Thread-confined observation of the built-in measurers for test diagnostics (decision 1419).
 * Normally there is no observer. The measurement path then does one lookup and returns the same value.
 * The observer must not call back into the measurer while installed.
 */
@FunctionalInterface
interface MeasurementObserver {
  ThreadLocal<MeasurementObserver> CURRENT = new ThreadLocal<>();

  enum Metric {
    WIDTH, HEIGHT, ASCENT
  }

  /** A null text denotes a vertical measurement for the font. */
  void measured(TextMeasurer measurer, String text, FontSpec font, Metric metric, double value);

  static double width(TextMeasurer measurer, String text, FontSpec font, double width) {
    return observe(measurer, text, font, Metric.WIDTH, width);
  }

  static double vertical(TextMeasurer measurer, FontSpec font, Metric metric, double value) {
    return observe(measurer, null, font, metric, value);
  }

  private static double observe(TextMeasurer measurer, String text, FontSpec font, Metric metric, double value) {
    MeasurementObserver observer = CURRENT.get();
    if (observer != null) {
      observer.measured(measurer, text, font, metric, value);
    }
    return value;
  }
}
