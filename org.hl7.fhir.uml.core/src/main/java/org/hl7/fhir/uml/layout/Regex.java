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

import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The core's entry point for regular expressions on source text. */
public final class Regex {
  private static final ThreadLocal<Budget> CURRENT = new ThreadLocal<>();
  private static final int POLL_INTERVAL = 4096;

  private Regex() {
  }

  /**
   * The active deadline expired inside a regex. This signal goes to the owning phase past the intermediate syntax
   * and internal-error handlers.
   */
  public static final class Expired extends Error {
    private static final long serialVersionUID = 1L;

    private Expired() {
      super("The layout time budget was exceeded", null, false, false);
    }
  }

  /** Shares one absolute deadline and sampling counter across matches in this thread's render phase. */
  public static void within(long deadline, Runnable task) {
    within(deadline, () -> {
      task.run();
      return null;
    });
  }

  /** Shares a deadline across matches and returns the phase's result. */
  public static <T> T within(long deadline, Supplier<T> task) {
    Budget previous = CURRENT.get();
    // a thread's cap (LayoutClock.capped) bounds every phase deadline, NO_DEADLINE included (decision 1441)
    long d = LayoutClock.clamp(deadline);
    CURRENT.set(d == LayoutClock.NO_DEADLINE ? null : new Budget(d));
    try {
      return task.get();
    } finally {
      if (previous == null) {
        CURRENT.remove();
      } else {
        CURRENT.set(previous);
      }
    }
  }

  /** Polls the phase deadline before a non-regex scan. */
  public static void checkDeadline() {
    Budget budget = CURRENT.get();
    if (budget != null) {
      budget.check();
    }
  }

  public static Pattern compile(String expression) {
    return Pattern.compile(expression);
  }

  public static Pattern compile(String expression, int flags) {
    return Pattern.compile(expression, flags);
  }

  public static Matcher on(Pattern pattern, CharSequence text) {
    return pattern.matcher(guarded(text));
  }

  public static boolean matches(CharSequence text, String expression) {
    return on(compile(expression), text).matches();
  }

  public static String replaceAll(CharSequence text, String expression, String replacement) {
    return replaceAll(on(compile(expression), text), replacement);
  }

  public static String replaceAll(Matcher matcher, String replacement) {
    return matcher.replaceAll(replacement);
  }

  public static String replaceFirst(CharSequence text, String expression, String replacement) {
    return on(compile(expression), text).replaceFirst(replacement);
  }

  public static String[] split(String text, String expression) {
    return split(text, expression, 0);
  }

  public static String[] split(String text, String expression, int limit) {
    // The JDK has a literal fast path for one non-metacharacter. It never enters the regex engine.
    if (expression.length() == 1 && !Character.isSurrogate(expression.charAt(0))
        && ".$|()[{^?*+\\".indexOf(expression.charAt(0)) < 0) {
      return text.split(expression, limit);
    }
    return split(compile(expression), text, limit);
  }

  public static String[] split(Pattern pattern, CharSequence text, int limit) {
    return pattern.split(guarded(text), limit);
  }

  private static CharSequence guarded(CharSequence text) {
    Budget budget = CURRENT.get();
    return budget == null ? text : new Checked(text, budget);
  }

  private static final class Budget {
    final long deadline;
    int remaining = POLL_INTERVAL;

    Budget(long deadline) {
      this.deadline = deadline;
    }

    void check() {
      if (LayoutClock.passed(deadline)) {
        throw new Expired();
      }
    }

    void read() {
      if (--remaining == 0) {
        remaining = POLL_INTERVAL;
        check();
      }
    }
  }

  private record Checked(CharSequence text, Budget budget) implements CharSequence {
    @Override
    public int length() {
      return text.length();
    }

    @Override
    public char charAt(int index) {
      budget.read();
      return text.charAt(index);
    }

    @Override
    public CharSequence subSequence(int start, int end) {
      return new Checked(text.subSequence(start, end), budget);
    }

    @Override
    public String toString() {
      return text.toString();
    }
  }
}
