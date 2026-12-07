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
import java.util.AbstractList;
import java.util.List;
import java.util.Objects;
import java.util.RandomAccess;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * The monotonic clock the block deadlines read (decisions 1406, 1416): {@link System#nanoTime()}, or,
 * inside {@link #with}, a clock the caller supplies for the current thread. A supplied clock must be on the
 * {@code System.nanoTime()} scale and never go back (a test adds a controlled offset to it, so expiry does not depend on
 * how fast the machine is). The clock is thread-confined, like the other drawing contexts: a clock set by
 * {@link #with} is seen only by the thread that set it, and only until {@code with} returns or throws.
 *
 * @apiNote Internal: not part of the supported API, which is the package {@code org.hl7.fhir.uml} (decision 1411). It
 *     is public only because the renderer and the family parsers and scenes, in other packages, read it; {@link #with}
 *     is a test seam and may change or go without notice.
 */
public final class LayoutClock {

  private static final ThreadLocal<LongSupplier> CURRENT = new ThreadLocal<>();
  /**
   * This thread's outer deadline ({@link #capped}) and its hard cap ({@link #hardCapped}, or {@link #NO_DEADLINE}), or
   * null for none.
   */
  private static final ThreadLocal<long[]> CAP = new ThreadLocal<>();

  /** No deadline: {@link #check} never stops a step that has none. */
  public static final long NO_DEADLINE = Long.MIN_VALUE;

  /**
   * Thrown by {@link #check} once a deadline has passed: the parse or drawing that polls it stops, and its caller reports
   * the block's budget error (decision 1416). Carries no stack trace.
   */
  public static final class Expired extends RuntimeException {
    private static final long serialVersionUID = 1L;

    Expired() {
      super("The layout time budget was exceeded", null, false, false);
    }
  }

  private LayoutClock() {
  }

  /** The current time ({@link System#nanoTime()} scale). */
  public static long nanoTime() {
    LongSupplier c = CURRENT.get();
    return c == null ? System.nanoTime() : c.getAsLong();
  }

  /**
   * True when {@code deadline} ({@link System#nanoTime()} scale), or this thread's {@link #capped cap} if it is earlier,
   * has passed.
   */
  public static boolean passed(long deadline) {
    long d = clamp(deadline);
    return nanoTime() - (d == NO_DEADLINE ? deadline : d) > 0;
  }

  /**
   * Throws {@link Expired} when {@code deadline}, or this thread's {@link #capped cap} if it is earlier, has passed; a
   * {@link #NO_DEADLINE} without a cap never does.
   */
  public static void check(long deadline) {
    long d = clamp(deadline);
    if (d != NO_DEADLINE && nanoTime() - d > 0) {
      throw new Expired();
    }
  }

  /**
   * Runs {@code body} with {@code cap} as an outer deadline for this thread (decision 1441): every deadline this class
   * hands out ({@link #after}) or reads ({@link #check}, {@link #passed}, {@link #left}, {@link #polled}), and every
   * deadline {@link Regex#within} sets, is at most the cap, a {@link #NO_DEADLINE} included. A cap already in force
   * stays when it is earlier; {@link #NO_DEADLINE} adds none. The previous cap is restored when {@code body} returns or
   * throws. Thread-confined, like {@link #with}.
   */
  public static <T> T capped(long cap, Supplier<T> body) {
    return capped(cap, false, body);
  }

  /**
   * As {@link #capped}, and the cap is also a hard one: {@link #softened} never lifts it. The total budget of a render
   * (decision 1441).
   */
  public static <T> T hardCapped(long cap, Supplier<T> body) {
    return capped(cap, true, body);
  }

  private static <T> T capped(long cap, boolean hard, Supplier<T> body) {
    long[] previous = CAP.get();
    long next = previous == null ? cap : earlier(previous[0], cap);
    long nextHard = previous == null ? NO_DEADLINE : previous[1];
    if (hard) {
      nextHard = earlier(nextHard, cap);
    }
    if (next == NO_DEADLINE) {
      return body.get();
    }
    return scoped(new long[] {next, nextHard}, body);
  }

  /**
   * Runs {@code body} with only this thread's hard cap ({@link #hardCapped}) in force: a fallback that a block runs once
   * its own deadline has passed (a data block's furniture as literal text) is still bounded by the total budget.
   */
  public static <T> T softened(Supplier<T> body) {
    long[] previous = CAP.get();
    if (previous == null || previous[0] == previous[1]) {
      return body.get();
    }
    return scoped(previous[1] == NO_DEADLINE ? null : new long[] {previous[1], previous[1]}, body);
  }

  private static <T> T scoped(long[] cap, Supplier<T> body) {
    long[] previous = CAP.get();
    if (cap == null) {
      CAP.remove();
    } else {
      CAP.set(cap);
    }
    try {
      return body.get();
    } finally {
      if (previous == null) {
        CAP.remove();
      } else {
        CAP.set(previous);
      }
    }
  }

  /**
   * Runs {@code body} with no cap, then restores the previous one: a render started from inside another (an include
   * resolver that renders) has only its own deadlines.
   */
  public static <T> T uncapped(Supplier<T> body) {
    long[] previous = CAP.get();
    CAP.remove();
    try {
      return body.get();
    } finally {
      if (previous != null) {
        CAP.set(previous);
      }
    }
  }

  /** This thread's cap ({@link #capped}), or {@link #NO_DEADLINE} when there is none. */
  public static long cap() {
    long[] c = CAP.get();
    return c == null ? NO_DEADLINE : c[0];
  }

  /** The earlier of {@code deadline} and this thread's cap; {@link #NO_DEADLINE} only when both are none. */
  public static long clamp(long deadline) {
    long[] c = CAP.get();
    return c == null ? deadline : earlier(deadline, c[0]);
  }

  /** The earlier of two deadlines, where {@link #NO_DEADLINE} is later than any other. */
  private static long earlier(long a, long b) {
    if (a == NO_DEADLINE) {
      return b;
    }
    if (b == NO_DEADLINE) {
      return a;
    }
    return a - b > 0 ? b : a;
  }

  /**
   * The time left until {@code deadline}, at least one nanosecond (a zero layout budget means the default one in
   * {@code LayoutOptions.withBudget}); throws {@link Expired} once it has passed (as {@link #check} does: a deadline
   * that is now is not yet passed).
   */
  public static Duration left(long deadline) {
    deadline = clamp(deadline);
    if (deadline == NO_DEADLINE) {
      return Duration.ofNanos(Long.MAX_VALUE / 4);
    }
    long left = deadline - nanoTime();
    if (left < 0) {
      throw new Expired();
    }
    return Duration.ofNanos(Math.max(1, left));
  }

  /**
   * {@code budget} in nanoseconds, at most {@code Long.MAX_VALUE / 4} (so a deadline counted from any clock reading
   * cannot overflow); a null budget, or one too long for a {@code long} of nanoseconds, is that maximum.
   */
  public static long nanos(Duration budget) {
    if (budget == null) {
      return Long.MAX_VALUE / 4;
    }
    try {
      return Math.min(budget.toNanos(), Long.MAX_VALUE / 4);
    } catch (ArithmeticException e) {
      return budget.isNegative() ? Long.MIN_VALUE / 4 : Long.MAX_VALUE / 4;
    }
  }

  /** The deadline {@code budget} from now ({@link System#nanoTime()} scale); a null budget is a deadline far away. */
  public static long after(Duration budget) {
    return clamp(nanoTime() + nanos(budget));
  }

  /**
   * {@code lines} as a list whose every {@code get} first {@link #check checks} {@code deadline} (decision 1416): a parse
   * that reads its lines through it stops at the deadline in every loop, a multi-line statement's included. With
   * {@link #NO_DEADLINE}, or a null list, the list itself.
   */
  public static <T> List<T> polled(List<T> lines, long deadline) {
    deadline = clamp(deadline);
    if (lines == null || deadline == NO_DEADLINE) {
      return lines;
    }
    return new Polled<>(lines, deadline);
  }

  private static final class Polled<T> extends AbstractList<T> implements RandomAccess {
    private final List<T> lines;
    private final long deadline;

    Polled(List<T> lines, long deadline) {
      this.lines = lines;
      this.deadline = deadline;
    }

    @Override
    public T get(int index) {
      check(deadline);
      return lines.get(index);
    }

    @Override
    public int size() {
      return lines.size();
    }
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
