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
package org.hl7.fhir.uml.preproc;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.layout.Regex;

/**
 * The expression language of the macro subset (docs/spec/stdlib.md section 3.3): string literals, numbers, bare
 * words, {@code $variables}, the operators {@code || && == != < <= > >= +} with parentheses, the built-in functions
 * {@code %true() %false() %n() %version() %not() %lower() %upper() %strlen() %substr() %string() %intval() %mod()}
 * and calls of user functions. A value is text; two numbers compare and add as numbers, everything else as text.
 * A string literal is never searched for {@code $names}.
 *
 * <p>
 * Text that is not an expression (a colour such as {@code #FFC}, two bare words) raises {@link NotExpression}; the
 * caller then uses the text itself. Everything is bounded by the {@link Env}.
 */
final class Expr {

  /** The version string {@code %version()} gives: the oracle pin (decision 1313). */
  static final String ORACLE_VERSION = "1.2026.10";

  /** The integers a sum is made of: up to {@value #MAX_DIGITS} digits, with an optional sign. */
  private static final Pattern INTEGER = Regex.compile("[-+]?\\d{1,18}");
  private static final int MAX_DIGITS = 18;
  private static final long MAX_INTEGER = 999_999_999_999_999_999L;
  private static final Pattern NUMBER = Regex.compile("-?\\d+(\\.\\d+)?");

  /** A value, and whether it stands for a variable that is not set (then {@code text} is its {@code $name}). */
  record Val(String text, boolean unset) {
    static Val of(String text) {
      return new Val(text, false);
    }

    static Val bool(boolean b) {
      return of(b ? "1" : "0");
    }

    /** False: the empty string, any zero, and a variable that is not set. */
    boolean truthy() {
      if (unset || text.isEmpty()) {
        return false;
      }
      BigDecimal n = number(text);
      return n == null || n.signum() != 0;
    }
  }

  /** What an expression needs from the preprocessor run that evaluates it. */
  interface Env {
    /** The value of a variable, or null when it is not set. */
    String variable(String name);

    /** The value a bare word stands for (a {@code !define} or a procedure parameter), or null. */
    String word(String word);

    boolean isFunction(String name);

    /** Calls a user function with evaluated arguments. */
    String call(String name, List<String> args);

    /** Counts one step against the run's budget; throws when it is spent. */
    void tick();

    /** Counts the work of copying or scanning this many characters against the run's budget. */
    void charge(long chars);

    /** Enters one more level of nested expression; throws when the nesting is too deep. */
    void enter();

    /** Leaves a level entered with {@link #enter()}. */
    void leave();

    /** The longest value allowed. */
    int maxChars();

    /** The instant {@code %date()} formats: read once when the render started (decision 1346). */
    java.time.Instant now();

    /** An exception that ends the run with this message. */
    RuntimeException error(String message);

    /** Reports expiry while reading a recognized user function call. */
    RuntimeException macroTimeout();
  }

  /** The text is not an expression. */
  static final class NotExpression extends RuntimeException {
    private static final long serialVersionUID = 1L;

    NotExpression() {
      super(null, null, false, false);
    }
  }

  private final String s;
  private final Env env;
  private int p;
  /** More than zero while the right side of a decided {@code &&} or {@code ||} is only being read, not evaluated. */
  private int skipping;

  private Expr(String s, Env env) {
    this.s = s;
    this.env = env;
  }

  /** Evaluates the whole text; throws {@link NotExpression} if it is not one. */
  static Val eval(String text, Env env) {
    Expr e = new Expr(text, env);
    Val v = e.or();
    e.skip();
    if (e.p < e.s.length()) {
      throw new NotExpression();
    }
    return v;
  }

  /** The value of an argument: its expression value, or its stripped text when it is not an expression. */
  static Val evalLoose(String text, Env env) {
    try {
      return eval(text, env);
    } catch (NotExpression e) {
      return Val.of(text.strip());
    }
  }

  /** The built-in function {@code name} applied to evaluated arguments, or null if there is no such function. */
  static String builtin(String name, List<String> a, java.time.Instant now) {
    switch (name) {
    case "true":
      return a.isEmpty() ? "1" : null;
    case "false":
      return a.isEmpty() ? "0" : null;
    case "n":
      return a.isEmpty() ? "\\n" : null;
    case "version":
      return a.isEmpty() ? ORACLE_VERSION : null;
    case "not":
      return a.size() == 1 ? (new Val(a.get(0), false).truthy() ? "0" : "1") : null;
    case "lower":
      return a.size() == 1 ? a.get(0).toLowerCase(Locale.ROOT) : null;
    case "upper":
      return a.size() == 1 ? a.get(0).toUpperCase(Locale.ROOT) : null;
    case "strlen":
      return a.size() == 1 ? Integer.toString(a.get(0).length()) : null;
    case "string":
      return a.size() == 1 ? a.get(0) : null;
    case "intval":
      return a.size() == 1 ? Long.toString(leadingInt(a.get(0))) : null;
    case "mod": {
      if (a.size() != 2) {
        return null;
      }
      long d = leadingInt(a.get(1));
      return d == 0 ? "0" : Long.toString(leadingInt(a.get(0)) % d);
    }
    case "date": {
      if (a.size() > 1) {
        return null;
      }
      String f = a.isEmpty() ? "yyyy-MM-dd'T'HH:mm:ss" : a.get(0).strip();
      if (f.length() >= 2 && f.charAt(0) == '\'' && f.charAt(f.length() - 1) == '\'') {
        f = f.substring(1, f.length() - 1);
      }
      try {
        java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat(f, Locale.ROOT);
        fmt.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        return fmt.format(java.util.Date.from(now));
      } catch (IllegalArgumentException e) {
        return null;
      }
    }
    case "substr": {
      if (a.size() < 2 || a.size() > 3) {
        return null;
      }
      String t = a.get(0);
      int from = (int) Math.max(0, Math.min(t.length(), leadingInt(a.get(1))));
      int len = a.size() == 3 ? (int) Math.max(0, Math.min(t.length() - from, leadingInt(a.get(2)))) : t.length() - from;
      return t.substring(from, from + len);
    }
    default:
      return null;
    }
  }

  /** The index of the {@code )} that closes the {@code (} at {@code open}, skipping quoted text; -1 if none. */
  static int matchParen(String s, int open) {
    int depth = 0;
    boolean quoted = false;
    for (int i = open; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == '"') {
        quoted = !quoted;
      } else if (!quoted) {
        if (c == '(') {
          depth++;
        } else if (c == ')' && --depth == 0) {
          return i;
        }
      }
    }
    return -1;
  }

  /** Splits at the commas outside quotes and parentheses; blank text is no argument at all. */
  static List<String> splitArgs(String inner) {
    List<String> out = new ArrayList<>();
    if (inner.isBlank()) {
      return out;
    }
    int depth = 0;
    int from = 0;
    boolean quoted = false;
    for (int i = 0; i < inner.length(); i++) {
      char c = inner.charAt(i);
      if (c == '"') {
        quoted = !quoted;
      } else if (!quoted) {
        if (c == '(') {
          depth++;
        } else if (c == ')') {
          depth--;
        } else if (c == ',' && depth == 0) {
          out.add(inner.substring(from, i));
          from = i + 1;
        }
      }
    }
    out.add(inner.substring(from));
    return out;
  }

  static BigDecimal number(String text) {
    String t = text.strip();
    return Regex.on(NUMBER, t).matches() ? new BigDecimal(t) : null;
  }

  private static long leadingInt(String text) {
    String t = text.strip();
    int i = 0;
    if (i < t.length() && (t.charAt(i) == '-' || t.charAt(i) == '+')) {
      i++;
    }
    int digits = i;
    while (i < t.length() && Character.isDigit(t.charAt(i)) && i - digits < MAX_DIGITS) {
      i++;
    }
    if (i == digits) {
      return 0;
    }
    return Long.parseLong(t.substring(t.charAt(0) == '+' ? 1 : 0, i));
  }

  // ------------------------------------------------------------------ grammar

  private void skip() {
    while (p < s.length() && Character.isWhitespace(s.charAt(p))) {
      p++;
    }
  }

  private boolean at(String op) {
    skip();
    return s.startsWith(op, p);
  }

  /** The right side of {@code ||} and {@code &&} is read but not evaluated when the left side has decided. */
  private Val or() {
    Val l = and();
    while (at("||")) {
      p += 2;
      boolean decided = skipping == 0 && l.truthy();
      skipping += decided ? 1 : 0;
      Val r = and();
      skipping -= decided ? 1 : 0;
      l = Val.bool(decided || r.truthy());
    }
    return l;
  }

  private Val and() {
    Val l = equality();
    while (at("&&")) {
      p += 2;
      boolean decided = skipping == 0 && !l.truthy();
      skipping += decided ? 1 : 0;
      Val r = equality();
      skipping -= decided ? 1 : 0;
      l = Val.bool(!decided && l.truthy() && r.truthy());
    }
    return l;
  }

  private Val equality() {
    Val l = relation();
    while (true) {
      boolean eq = at("==");
      if (!eq && !at("!=")) {
        return l;
      }
      p += 2;
      Val r = relation();
      // a variable that is not set is not equal to anything, itself included (docs/spec/stdlib.md 3.3)
      l = Val.bool(l.unset() || r.unset() ? !eq : compare(l, r) == 0 == eq);
    }
  }

  private Val relation() {
    Val l = sum();
    while (true) {
      String op = at("<=") ? "<=" : at(">=") ? ">=" : at("<") ? "<" : at(">") ? ">" : null;
      if (op == null) {
        return l;
      }
      p += op.length();
      Val r = sum();
      int c = compare(l, r);
      l = Val.bool(switch (op) {
      case "<=" -> c <= 0;
      case ">=" -> c >= 0;
      case "<" -> c < 0;
      default -> c > 0;
      });
    }
  }

  private Val sum() {
    Val l = primary();
    while (at("+")) {
      p++;
      Val r = primary();
      if (skipping > 0) {
        // the operand is only read, not evaluated: no arithmetic, conversion or concatenation, so no overflow error
        l = Val.of("");
        continue;
      }
      env.tick();
      String a = l.text();
      String b = r.text();
      if (!l.unset() && !r.unset() && Regex.on(INTEGER, a.strip()).matches() && Regex.on(INTEGER, b.strip()).matches()) {
        long total = Long.parseLong(a.strip()) + Long.parseLong(b.strip());
        if (Math.abs(total) > MAX_INTEGER) {
          throw env.error("A number is longer than " + MAX_DIGITS + " digits");
        }
        l = Val.of(Long.toString(total));
      } else {
        if ((long) a.length() + b.length() > env.maxChars()) {
          throw env.error("A value is longer than " + env.maxChars() + " characters");
        }
        env.charge((long) a.length() + b.length());
        l = Val.of(a + b);
      }
    }
    return l;
  }

  private static int compare(Val a, Val b) {
    BigDecimal x = a.unset() ? null : number(a.text());
    BigDecimal y = b.unset() ? null : number(b.text());
    if (x != null && y != null) {
      return x.compareTo(y);
    }
    return Integer.signum(a.text().compareTo(b.text()));
  }

  private Val primary() {
    env.tick();
    skip();
    if (p >= s.length()) {
      throw new NotExpression();
    }
    char c = s.charAt(p);
    if (c == '(') {
      p++;
      env.enter();
      Val v;
      try {
        v = or();
      } finally {
        env.leave();
      }
      skip();
      if (p >= s.length() || s.charAt(p) != ')') {
        throw new NotExpression();
      }
      p++;
      return v;
    }
    if (c == '-' && p + 1 < s.length() && Character.isDigit(s.charAt(p + 1))) {
      // a negative number is one token: -2+3 is 1
      int from = p++;
      while (p < s.length() && Character.isDigit(s.charAt(p))) {
        p++;
      }
      if (p + 1 < s.length() && s.charAt(p) == '.' && Character.isDigit(s.charAt(p + 1))) {
        p++;
        while (p < s.length() && Character.isDigit(s.charAt(p))) {
          p++;
        }
      }
      return Val.of(s.substring(from, p));
    }
    if (c == '"') {
      int end = s.indexOf('"', p + 1);
      if (end < 0) {
        throw new NotExpression();
      }
      env.charge(end - p);
      String lit = s.substring(p + 1, end);
      p = end + 1;
      return Val.of(lit);
    }
    if (c == '$') {
      int from = ++p;
      while (p < s.length() && Preprocessor.isNameChar(s.charAt(p))) {
        p++;
      }
      if (p == from) {
        throw new NotExpression();
      }
      String name = s.substring(from, p);
      String v = env.variable(name);
      return v == null ? new Val("$" + name, true) : Val.of(v);
    }
    if (c == '%') {
      int from = ++p;
      while (p < s.length() && Character.isLetter(s.charAt(p))) {
        p++;
      }
      String name = s.substring(from, p);
      if (p >= s.length() || s.charAt(p) != '(') {
        throw new NotExpression();
      }
      List<String> args = argumentValues();
      if (skipping > 0) {
        return Val.of("");
      }
      String v = builtin(name, args, env.now());
      if (v == null) {
        throw new NotExpression();
      }
      env.charge(v.length());
      if (v.length() > env.maxChars()) {
        throw env.error("A value is longer than " + env.maxChars() + " characters");
      }
      return Val.of(v);
    }
    if (Preprocessor.isNameChar(c)) {
      int from = p;
      while (p < s.length() && Preprocessor.isNameChar(s.charAt(p))) {
        p++;
      }
      if (Character.isDigit(c) && p + 1 < s.length() && s.charAt(p) == '.' && Character.isDigit(s.charAt(p + 1))) {
        p++;
        while (p < s.length() && Character.isDigit(s.charAt(p))) {
          p++;
        }
      }
      String word = s.substring(from, p);
      if (p < s.length() && s.charAt(p) == '(' && env.isFunction(word)) {
        try {
          List<String> args = argumentValues();
          return Val.of(skipping > 0 ? "" : env.call(word, args));
        } catch (Regex.Expired | LayoutClock.Expired e) {
          throw env.macroTimeout();
        }
      }
      String w = env.word(word);
      return Val.of(w != null ? w : word);
    }
    throw new NotExpression();
  }

  /** Reads {@code ( args )} at the current position and returns the evaluated arguments. */
  private List<String> argumentValues() {
    int close = matchParen(s, p);
    env.charge((close < 0 ? s.length() : close + 1) - p);
    if (close < 0) {
      throw new NotExpression();
    }
    List<String> out = new ArrayList<>();
    if (skipping > 0) {
      // the arguments of a call that is not made are not evaluated
      p = close + 1;
      return out;
    }
    env.enter();
    try {
      for (String a : splitArgs(s.substring(p + 1, close))) {
        out.add(evalLoose(a, env).text());
      }
    } finally {
      env.leave();
    }
    p = close + 1;
    return out;
  }
}
