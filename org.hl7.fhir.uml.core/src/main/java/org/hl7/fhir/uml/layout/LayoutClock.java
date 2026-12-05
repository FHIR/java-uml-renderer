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
package org.hl7.fhir.uml.layout;

import java.util.Objects;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * The monotonic clock the class and object diagram deadlines read (decision 1406): {@link System#nanoTime()}, or,
 * inside {@link #with}, a clock the caller supplies for the current thread. A supplied clock must be on the
 * {@code System.nanoTime()} scale and never go back (a test adds a controlled offset to it, so expiry does not depend on
 * how fast the machine is). The clock is thread-confined, like the other drawing contexts: a clock set by
 * {@link #with} is seen only by the thread that set it, and only until {@code with} returns or throws.
 *
 * @apiNote Internal: not part of the supported API, which is the package {@code org.hl7.fhir.uml} (decision 1411). It
 *     is public only because the renderer and the class and object parsers, in other packages, read it; {@link #with}
 *     is a test seam and may change or go without notice.
 */
public final class LayoutClock {

  private static final ThreadLocal<LongSupplier> CURRENT = new ThreadLocal<>();

  private LayoutClock() {
  }

  /** The current time ({@link System#nanoTime()} scale). */
  public static long nanoTime() {
    LongSupplier c = CURRENT.get();
    return c == null ? System.nanoTime() : c.getAsLong();
  }

  /** True when {@code deadline} ({@link System#nanoTime()} scale) has passed. */
  public static boolean passed(long deadline) {
    return nanoTime() - deadline > 0;
  }

  /** Runs {@code body} with {@code clock} as this thread's clock, then restores the previous one. */
  public static <T> T with(LongSupplier clock, Supplier<T> body) {
    Objects.requireNonNull(clock, "clock");
    LongSupplier previous = CURRENT.get();
    CURRENT.set(clock);
    try {
      return body.get();
    } finally {
      if (previous == null) {
        CURRENT.remove();
      } else {
        CURRENT.set(previous);
      }
    }
  }
}
