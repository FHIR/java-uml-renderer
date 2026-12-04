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

import java.util.function.Supplier;

/**
 * The wrap width ({@code skinparam wrapWidth}) that the text layouts of one drawing step take by default. The graph
 * families lay out text in many places; a step that builds a scene runs inside {@link #with} and every
 * {@link LayoutOptions#of} created meanwhile on this thread wraps at the width and writes its lines word by word
 * (defaults.md 10). Outside such a step the width is 0 and nothing changes, so the page furniture (title, header,
 * footer, caption, legend), laid out afterwards, is not affected.
 */
public final class WrapContext {

  private static final ThreadLocal<Double> CURRENT = ThreadLocal.withInitial(() -> 0.0);

  /**
   * A width no line reaches: text is written word by word and never broken (a description diagram's link labels
   * under {@code maxMessageSize}: the oracle keeps them on one line, defaults.md 10, corpus overall-process).
   */
  public static final double NEVER_BREAK = 1e9;

  private WrapContext() {}

  /** The wrap width in force on this thread; 0 for none. */
  public static double current() {
    return CURRENT.get();
  }

  /** Runs {@code body} with {@code width} as the wrap width (0 or less: none); the previous width is restored. */
  public static <T> T with(double width, Supplier<T> body) {
    double previous = CURRENT.get();
    CURRENT.set(width > 0 ? width : 0);
    try {
      return body.get();
    } finally {
      CURRENT.set(previous);
    }
  }
}
