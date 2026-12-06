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

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.Limits;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.source.SourceLine;

/**
 * The sprites a diagram defines (docs/spec/sprites.md, decisions 1315 and 1317). {@link #collect} reads the
 * {@code sprite} definitions out of the preprocessed lines before any family parser runs, so a use may precede its
 * definition and every family shares one store. The set that is current while a diagram is rendered is held in a
 * thread-local scope ({@link #within}); {@link CreoleParser} looks sprite tokens up in it. The scope is entered and
 * left inside one {@code render} call, so no state outlives it.
 *
 * <p>
 * Sprite input is untrusted, so the work it can cause is bounded by the {@link Limits}: reading the definitions is
 * linear in the source and checks the layout clock; the shapes and path segments of all definitions, and again of all
 * the uses ({@link #find} charges each use), are bounded by {@link Budget#limit}; going over is an error issue and the
 * diagram has no image.
 */
public final class SpriteSet {

  /** A set with no sprite. */
  public static final SpriteSet EMPTY = new SpriteSet(Map.of(), 0);

  /**
   * What {@link #collect} found: the set, the problems with definitions, and the lines that remain for the family
   * parsers: those without the inline svg and library definitions, which are fully handled here.
   */
  public record Collected(SpriteSet set, List<Issue> issues, List<SourceLine> lines) {
    public boolean hasErrors() {
      return issues.stream().anyMatch(Issue::isError);
    }
  }

  /**
   * The bounds of one diagram's sprites: a clock, the deepest svg nesting, and the number of shapes plus path
   * segments all the definitions may hold in total (and, per set, all the uses may draw).
   */
  static final class Budget {
    private final long deadline;
    private final int maxDepth;
    private final long limit;
    private long remaining;

    Budget(long deadline, int maxDepth, long limit) {
      this.deadline = deadline;
      this.maxDepth = maxDepth;
      this.limit = limit;
      this.remaining = limit;
    }

    /** The bounds for the bundled library sprites, which are our own data: generous, and no clock. */
    static Budget trusted() {
      return new Budget(System.nanoTime() + Long.MAX_VALUE / 4, 1000, Integer.MAX_VALUE);
    }

    boolean timeUp() {
      return System.nanoTime() - deadline > 0;
    }

    int maxDepth() {
      return maxDepth;
    }

    long limit() {
      return limit;
    }

    int remaining() {
      return (int) Math.min(Integer.MAX_VALUE, remaining);
    }

    /** Takes {@code weight} from the definitions' share; false (and nothing taken) when it is not there. */
    boolean charge(long weight) {
      if (weight > remaining) {
        return false;
      }
      remaining -= weight;
      return true;
    }
  }

  private static final ThreadLocal<SpriteSet> CURRENT = new ThreadLocal<>();

  /** The least work a sprite budget allows, whatever the output limit. */
  private static final long MIN_WORK = 1000;
  /** Output characters one shape or segment may cost: the work limit is the output limit over this. */
  static final long CHARS_PER_WORK = 128;

  private static final Pattern NAME = Regex.compile("\\$?+([A-Za-z0-9_-]++)");
  private static final Pattern JAR = Regex.compile("jar:([^/\\s]++)/(\\S++)");

  private final Map<String, Sprite> byName;
  private final long useLimit;
  private long used;
  private boolean exceeded;

  private SpriteSet(Map<String, Sprite> byName, long useLimit) {
    this.byName = byName;
    this.useLimit = useLimit;
  }

  /** The set of the diagram being rendered on this thread; {@link #EMPTY} outside a {@link #within} scope. */
  public static SpriteSet current() {
    SpriteSet s = CURRENT.get();
    return s == null ? EMPTY : s;
  }

  /** The standard library's {@code archimate/<name>} sprite, or null. */
  public static Sprite archimate(String name) {
    return SpriteLibrary.hasArchimate(name) ? SpriteLibrary.archimate(name) : null;
  }

  /**
   * The standard library's {@code archimate/<name>} sprite for one use, or null when there is none or the diagram's
   * work limit is spent. Like {@link #find}, each use costs the sprite's weight against the diagram's limit and going
   * over sets {@link #exceeded}; outside a {@link #within} scope nothing is metered (decision 1345).
   */
  public static Sprite useArchimate(String name) {
    Sprite sp = archimate(name);
    if (sp == null) {
      return null;
    }
    SpriteSet cur = CURRENT.get();
    return cur == null ? sp : cur.charge(sp);
  }

  private Sprite charge(Sprite s) {
    if (exceeded) {
      return null;
    }
    used += s.weight();
    if (used > useLimit) {
      exceeded = true;
      return null;
    }
    return s;
  }

  /** Whether the standard library has {@code archimate/<name>}. */
  public static boolean hasArchimate(String name) {
    return SpriteLibrary.hasArchimate(name);
  }

  /** Whether a {@link #within} scope is active on this thread (the caller has collected the sprites already). */
  public static boolean inScope() {
    return CURRENT.get() != null;
  }

  /** Runs {@code body} with {@code set} as the current set, restoring the previous one afterwards. */
  public static <T> T within(SpriteSet set, Supplier<T> body) {
    SpriteSet before = CURRENT.get();
    CURRENT.set(set);
    try {
      return body.get();
    } finally {
      if (before == null) {
        CURRENT.remove();
      } else {
        CURRENT.set(before);
      }
    }
  }

  /**
   * The sprite called {@code name} (case sensitive), or null. Each successful lookup is one use and costs the sprite's
   * weight; when the uses of the diagram add up to more than the work limit the lookup fails from then on and
   * {@link #exceeded} is true, so the sprite is never expanded. A set belongs to one render on one thread.
   */
  public Sprite find(String name) {
    Sprite s = byName.get(name);
    return s == null ? null : charge(s);
  }

  /** Whether the uses of the sprites asked for more than the diagram's work limit allows. */
  public boolean exceeded() {
    return exceeded;
  }

  /** The work limit of uses: shapes and path segments all the uses of a diagram may draw in all. */
  public long useLimit() {
    return useLimit;
  }

  public boolean isEmpty() {
    return byName.isEmpty();
  }

  /** The work limit for {@code limits}: its output size over {@value #CHARS_PER_WORK} characters, at least 1000. */
  static long workLimit(Limits limits) {
    return Math.max(MIN_WORK, limits.maxOutputChars() / CHARS_PER_WORK);
  }

  /** The clock reading at which {@code limits}' layout budget, started at {@code startNanos}, is used up. */
  public static long deadline(long startNanos, Limits limits) {
    Duration d = limits.layoutBudget();
    long nanos;
    try {
      nanos = d.toNanos();
    } catch (ArithmeticException e) {
      nanos = Long.MAX_VALUE / 4;
    }
    return startNanos + Math.min(nanos, Long.MAX_VALUE / 4);
  }

  /** {@link #collect(List, String, Limits, long)} with the default limits and a fresh clock. */
  public static Collected collect(List<SourceLine> lines, String file) {
    Limits lim = Limits.defaults();
    return collect(lines, file, lim, deadline(System.nanoTime(), lim));
  }

  /**
   * Reads every {@code sprite} definition of {@code lines}: an inline {@code <svg>} (on one line or several), a
   * {@code jar:archimate/<name>} or {@code jar:material/<name>} library sprite, or a pixel sprite (not supported: a warning, the sprite is not
   * defined). A later definition of a name replaces an earlier one. A line inside a multi-line note, legend, header,
   * footer, title, caption or reference body is text, not a definition. Errors: a malformed definition ({@code Syntax
   * Error?}), an unknown library name, an svg without a size or without its closing tag, a sprite over the bounds of
   * {@code limits}, and a clock past {@code deadlineNanos}. The work is linear in the lines.
   */
  public static Collected collect(List<SourceLine> lines, String file, Limits limits, long deadlineNanos) {
    boolean any = false;
    for (SourceLine sl : lines) {
      if (startsSprite(sl.text())) {
        any = true;
        break;
      }
    }
    if (!any) {
      // no definitions, but the library icons a family may draw by itself are still metered (decision 1345)
      return new Collected(new SpriteSet(Map.of(), workLimit(limits)), List.of(), lines);
    }
    Budget budget = new Budget(deadlineNanos, limits.maxNestingDepth(), workLimit(limits));
    List<Issue> issues = new ArrayList<>();
    Map<String, Sprite> sprites = new HashMap<>();
    List<SourceLine> rest = new ArrayList<>(lines.size());
    Bodies bodies = new Bodies(lines);
    for (int i = 0; i < lines.size(); i++) {
      SourceLine sl = lines.get(i);
      if ((i & 255) == 0 && budget.timeUp()) {
        issues.add(sl.report(Issue.Severity.ERROR, file, "The layout time budget was exceeded"));
        break;
      }
      String t = sl.text();
      int literalEnd = bodies.endOfBody(i);
      if (literalEnd > i) {
        // the body of a multi-line note and the like is text: keep it for the family parser
        for (int k = i; k <= literalEnd; k++) {
          rest.add(lines.get(k));
        }
        i = literalEnd;
        continue;
      }
      if (!startsSprite(t)) {
        rest.add(sl);
        continue;
      }
      int a = skipBlank(t, 0) + 6;
      if (a >= t.length() || !Character.isWhitespace(t.charAt(a))) {
        rest.add(sl);
        continue;
      }
      a = skipBlank(t, a);
      int b = a;
      while (b < t.length() && !Character.isWhitespace(t.charAt(b))) {
        b++;
      }
      if (b == a) {
        rest.add(sl);
        continue;
      }
      String token = t.substring(a, b);
      String rest0 = t.substring(b).strip();
      Matcher nm = Regex.on(NAME, token);
      if (!nm.matches()) {
        if (token.startsWith("$") || rest0.startsWith("<svg") || rest0.startsWith("jar:") || rest0.startsWith("[")) {
          issues.add(sl.report(Issue.Severity.ERROR, file, "Syntax Error?"));
          continue;
        }
        rest.add(sl);
        continue;
      }
      String name = nm.group(1);
      if (rest0.regionMatches(true, 0, "<svg", 0, 4)) {
        StringBuilder svg = new StringBuilder(rest0);
        SvgEnd end = new SvgEnd();
        boolean closed = end.feed(rest0);
        int j = i;
        while (!closed && ++j < lines.size()) {
          String more = lines.get(j).text();
          svg.append('\n').append(more);
          closed = end.feed(more);
          if ((j & 255) == 0 && budget.timeUp()) {
            issues.add(sl.report(Issue.Severity.ERROR, file, "The layout time budget was exceeded"));
            return finish(sprites, issues, rest, limits);
          }
        }
        if (!closed) {
          issues.add(sl.report(Issue.Severity.ERROR, file, "Syntax Error?"));
          break;
        }
        i = j;
        SpriteMarkupReader.Result r = SpriteMarkupReader.parse(name, svg.toString(), budget);
        if (r.sprite() == null) {
          issues.add(sl.report(Issue.Severity.ERROR, file, r.error()));
        } else {
          sprites.put(name, r.sprite());
        }
      } else if (rest0.startsWith("jar:")) {
        Matcher jm = Regex.on(JAR, rest0);
        Sprite lib = !jm.matches() ? null : jm.group(1).equals("archimate") ? SpriteLibrary.archimate(jm.group(2))
            : jm.group(1).equals("material") ? MaterialIcons.sprite(name, jm.group(2)) : null;
        if (lib == null) {
          String what = jm.matches() ? jm.group(1) + "/" + jm.group(2) : rest0.substring(4);
          issues.add(sl.report(Issue.Severity.ERROR, file, "Bundled sprite not found: " + what));
        } else if (!budget.charge(1)) {
          issues.add(sl.report(Issue.Severity.ERROR, file, "The sprites of the diagram are too complex"));
        } else {
          sprites.put(name, lib.named(name));
        }
      } else if (rest0.startsWith("[")) {
        // a pixel sprite stays in the lines: the family parsers check its data (decision 1315)
        issues.add(sl.report(Issue.Severity.WARNING, file, "Pixel sprites are not supported; sprite " + name
            + " is ignored"));
        rest.add(sl);
      } else {
        rest.add(sl);
      }
    }
    return finish(sprites, issues, rest, limits);
  }

  private static Collected finish(Map<String, Sprite> sprites, List<Issue> issues, List<SourceLine> rest,
      Limits limits) {
    return new Collected(new SpriteSet(sprites, workLimit(limits)), issues, rest);
  }

  private static int skipBlank(String t, int from) {
    int i = from;
    while (i < t.length() && Character.isWhitespace(t.charAt(i))) {
      i++;
    }
    return i;
  }

  /** Whether the line starts, after blanks, with the word {@code sprite} (a quick test; the parse follows). */
  private static boolean startsSprite(String t) {
    int i = skipBlank(t, 0);
    return t.length() - i >= 7 && t.regionMatches(true, i, "sprite", 0, 6);
  }

  /**
   * Finds where an inline svg ends, line by line, without re-reading what came before: the end is the first
   * {@code </svg>} that is not inside a comment, and an unclosed comment runs to the end of the text.
   */
  private static final class SvgEnd {
    private boolean inComment;

    /** Reads the next line; true when it holds the closing tag. */
    boolean feed(String line) {
      int p = 0;
      int n = line.length();
      while (p < n) {
        if (inComment) {
          int e = line.indexOf("-->", p);
          if (e < 0) {
            return false;
          }
          inComment = false;
          p = e + 3;
          continue;
        }
        int lt = line.indexOf('<', p);
        if (lt < 0) {
          return false;
        }
        if (line.startsWith("<!--", lt)) {
          inComment = true;
          p = lt + 4;
          continue;
        }
        if (line.regionMatches(true, lt, "</svg", 0, 5)) {
          int q = lt + 5;
          if (q >= n || line.charAt(q) == '>' || Character.isWhitespace(line.charAt(q))) {
            while (q < n && line.charAt(q) != '<' && line.charAt(q) != '>') {
              q++;
            }
            if (q < n && line.charAt(q) == '>') {
              return true;
            }
          }
        }
        p = lt + 1;
      }
      return false;
    }
  }

  /**
   * The multi-line bodies of the lines: a note, legend, header, footer, title, caption or reference that opens without
   * text on its line and has an {@code end ...} line later holds literal text. Openers are found on demand and
   * terminators by one pass with a binary search, so the cost is linear in the lines.
   */
  private static final class Bodies {
    private final List<SourceLine> lines;
    private final Map<String, int[]> ends = new HashMap<>();

    Bodies(List<SourceLine> lines) {
      this.lines = lines;
      Map<String, List<Integer>> found = new HashMap<>();
      for (int i = 0; i < lines.size(); i++) {
        String kind = terminator(lines.get(i).text());
        if (kind != null) {
          found.computeIfAbsent(kind, k -> new ArrayList<>()).add(i);
        }
      }
      for (Map.Entry<String, List<Integer>> e : found.entrySet()) {
        ends.put(e.getKey(), e.getValue().stream().mapToInt(Integer::intValue).toArray());
      }
    }

    /** The index of the {@code end} line closing a body opened at line {@code i}, or {@code i} when none opens. */
    int endOfBody(int i) {
      if (ends.isEmpty()) {
        return i;
      }
      String kind = opener(lines.get(i).text());
      int[] e = kind == null ? null : ends.get(kind);
      if (e == null) {
        return i;
      }
      int at = Arrays.binarySearch(e, i + 1);
      int idx = at >= 0 ? at : -at - 1;
      return idx < e.length ? e[idx] : i;
    }

    private static String terminator(String text) {
      String s = text.strip().toLowerCase(Locale.ROOT);
      if (!s.startsWith("end")) {
        return null;
      }
      return kindOf(s.substring(3).strip());
    }

    private static String kindOf(String word) {
      return switch (word) {
        case "note", "rnote", "hnote" -> "note";
        case "legend", "header", "footer", "title", "caption", "ref" -> word;
        default -> null;
      };
    }

    /** The kind of body a line opens, or null: one that carries no text of its own after the keyword. */
    private static String opener(String text) {
      String s = text.strip().toLowerCase(Locale.ROOT);
      if (s.isEmpty()) {
        return null;
      }
      char c = s.charAt(0);
      if (c != 'n' && c != 'r' && c != 'h' && c != 'f' && c != 'l' && c != 't' && c != 'c') {
        return null;
      }
      String[] w = Regex.split(s, "\\s+", 3);
      String first = w[0];
      if (first.equals("floating") && w.length > 1 && w[1].equals("note")) {
        return noteOpens(s.substring(s.indexOf("note") + 4)) ? "note" : null;
      }
      switch (first) {
        case "note", "rnote", "hnote":
          return noteOpens(s.substring(first.length())) ? "note" : null;
        case "legend":
          return alignOnly(w, 1) ? "legend" : null;
        case "header", "footer", "title", "caption":
          return w.length == 1 ? first : null;
        case "left", "right", "center":
          if (w.length == 2 && (w[1].equals("header") || w[1].equals("footer"))) {
            return w[1];
          }
          return null;
        case "ref":
          return w.length > 1 && w[1].equals("over") && s.indexOf(':') < 0 ? "ref" : null;
        default:
          return null;
      }
    }

    private static boolean alignOnly(String[] w, int from) {
      String rest = String.join(" ", Arrays.copyOfRange(w, from, w.length)).trim();
      if (rest.isEmpty()) {
        return true;
      }
      for (String x : Regex.split(rest, "\\s+")) {
        if (!x.equals("left") && !x.equals("right") && !x.equals("center") && !x.equals("top")
            && !x.equals("bottom")) {
          return false;
        }
      }
      return true;
    }

    /** A note without a colon and not of the one-line {@code note "text" as N} form opens a multi-line body. */
    private static boolean noteOpens(String afterKeyword) {
      if (!afterKeyword.isEmpty() && !Character.isWhitespace(afterKeyword.charAt(0))) {
        return false;
      }
      String s = afterKeyword.strip();
      if (s.startsWith("\"")) {
        return false;
      }
      boolean quoted = false;
      for (int i = 0; i < s.length(); i++) {
        char c = s.charAt(i);
        if (c == '"') {
          quoted = !quoted;
        } else if (c == ':' && !quoted) {
          return false;
        }
      }
      return true;
    }
  }
}
