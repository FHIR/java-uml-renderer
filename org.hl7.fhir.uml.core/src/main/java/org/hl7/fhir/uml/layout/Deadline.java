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

import java.time.Duration;

/**
 * Cooperative deadline. Steps poll {@link #expired()} and switch to cheaper fallbacks once it returns true. The clock
 * is read only every few polls; once expired it stays expired.
 */
final class Deadline {

  private final long end;
  private int polls;
  private boolean expired;

  Deadline(Duration budget) {
    long nanos;
    try {
      nanos = budget.toNanos();
    } catch (ArithmeticException e) {
      nanos = Long.MAX_VALUE / 4;
    }
    long now = System.nanoTime();
    this.end = now + Math.min(nanos, Long.MAX_VALUE / 4);
  }

  private Deadline(long end, boolean expired) {
    this.end = end;
    this.expired = expired;
  }

  /** A deadline that expires after {@code slice} from now, or when this one does, whichever is first. */
  Deadline within(Duration slice) {
    long nanos;
    try {
      nanos = slice.toNanos();
    } catch (ArithmeticException e) {
      nanos = Long.MAX_VALUE / 4;
    }
    long own = System.nanoTime() + Math.min(nanos, Long.MAX_VALUE / 4);
    return new Deadline(Math.min(end, own), expired);
  }

  boolean expired() {
    if (expired) {
      return true;
    }
    if ((++polls & 63) == 0 && System.nanoTime() - end > 0) {
      expired = true;
    }
    return expired;
  }

  /** Reads the clock now (for coarse checks between steps). */
  boolean expiredNow() {
    if (!expired && System.nanoTime() - end > 0) {
      expired = true;
    }
    return expired;
  }
}
