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

import java.time.Duration;
import java.util.Objects;
import org.hl7.fhir.uml.layout.LayoutClock;

/**
 * A total time budget shared by many renders: the caller makes one, for example per IG build, and passes it to every
 * {@link RenderRequest} or to the {@link UmlRenderer.Builder} (decision 1441). It is an absolute deadline on the
 * monotonic clock, fixed when it is made, so renders that run one after another or at the same time all stop at the same
 * moment. Immutable and thread-safe.
 *
 * <p>A render that starts after the deadline draws nothing and reports one error with the code
 * {@link Issue.Code#TOTAL_TIME_BUDGET_EXCEEDED}. A render that is running when it passes stops at its next deadline
 * check, or when the block being drawn finishes: that block and every later block of that source report that error and
 * produce no image; images of blocks finished before it are kept. Each render is still bounded by its own {@link Limits#layoutBudget()} as well.
 */
public final class RenderBudget {

  private final Duration total;
  private final long deadline;

  private RenderBudget(Duration total, long deadline) {
    this.total = total;
    this.deadline = deadline;
  }

  /** A budget of {@code total} from now; {@code total} must be positive. */
  public static RenderBudget startingNow(Duration total) {
    Objects.requireNonNull(total, "total");
    if (total.isNegative() || total.isZero()) {
      throw new IllegalArgumentException("total must be positive");
    }
    long deadline = LayoutClock.nanoTime() + LayoutClock.nanos(total);
    // a deadline that wraps to the no-deadline sentinel is one nanosecond earlier, so it still caps every render
    return new RenderBudget(total, deadline == LayoutClock.NO_DEADLINE ? deadline - 1 : deadline);
  }

  /** The budget it was made with. */
  public Duration total() {
    return total;
  }

  /** The time left, zero once it has run out. */
  public Duration remaining() {
    long left = deadline - LayoutClock.nanoTime();
    return left > 0 ? Duration.ofNanos(left) : Duration.ZERO;
  }

  /** True once the deadline has passed. */
  public boolean exhausted() {
    return LayoutClock.nanoTime() - deadline > 0;
  }

  /** The deadline ({@link System#nanoTime()} scale). */
  long deadline() {
    return deadline;
  }

  @Override
  public String toString() {
    return "RenderBudget[total=" + total + ", remaining=" + remaining() + "]";
  }
}
