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
package org.hl7.fhir.uml.style;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.layout.Regex;

/**
 * The rules of the {@code <style>} blocks of a diagram (docs/spec/style-blocks.md). A rule is a selector path
 * (outermost block first) and its properties. Selectors and property names are lower case. A query describes one
 * element: its diagram wrapper name, the element selectors it answers to ({@code node}, {@code rootnode}), its
 * classes (stereotypes) and, for trees, its depth. {@link #get} merges the matching rules property by property:
 * a class selector beats the element selectors, a rule inside the diagram wrapper beats the same rule at top level,
 * {@code element} and {@code root} rules rank lowest, and for equal rank the later rule wins (spec section 2).
 */
public final class StyleSheet {

  /** The sheet with no rules. */
  public static final StyleSheet EMPTY = new StyleSheet(List.of());

  private static final Pattern DEPTH = Regex.compile(":depth\\((\\d+)\\)");

  /**
   * One rule: {@code path} is the chain of selectors from the outermost block to the block holding
   * {@code properties}; {@code order} is the position in the source.
   */
  public record Rule(List<String> path, Map<String, String> properties, int order) {
    public Rule {
      path = List.copyOf(path);
      properties = Map.copyOf(properties);
    }
  }

  /**
   * What a lookup is for.
   *
   * @param diagram the diagram wrapper name, lower case ({@code mindmapdiagram}), or empty
   * @param elements the element selectors the element answers to, lower case
   * @param classes the classes (stereotypes) of the element, lower case, without the dot
   * @param depth the depth for {@code :depth(n)} selectors, or -1
   */
  public record Query(String diagram, List<String> elements, Set<String> classes, int depth) {
    public Query {
      elements = List.copyOf(elements);
      classes = Set.copyOf(classes);
    }

    /** A query for one element selector without classes or depth. */
    public static Query of(String diagram, String... elements) {
      return new Query(diagram, List.of(elements), Set.of(), -1);
    }
  }

  private final List<Rule> rules;

  public StyleSheet(List<Rule> rules) {
    this.rules = List.copyOf(rules);
  }

  public boolean isEmpty() {
    return rules.isEmpty();
  }

  public List<Rule> rules() {
    return rules;
  }

  /** A sheet holding this sheet's rules followed by the other's (later rules win ties). */
  public StyleSheet merge(StyleSheet other) {
    if (other.isEmpty()) {
      return this;
    }
    if (isEmpty()) {
      return other;
    }
    List<Rule> all = new ArrayList<>(rules);
    int base = all.size();
    for (Rule r : other.rules) {
      all.add(new Rule(r.path(), r.properties(), base + r.order()));
    }
    return new StyleSheet(all);
  }

  /** The value of {@code property} (any case) for the queried element, if a rule sets it. */
  public Optional<String> get(Query q, String property) {
    String prop = property.toLowerCase(Locale.ROOT);
    String best = null;
    long bestKey = Long.MIN_VALUE;
    for (Rule r : rules) {
      String v = r.properties().get(prop);
      if (v == null) {
        continue;
      }
      long score = score(r.path(), q);
      if (score == Long.MIN_VALUE) {
        continue;
      }
      long key = score * 1_000_000L + r.order();
      if (key >= bestKey) {
        bestKey = key;
        best = v;
      }
    }
    return Optional.ofNullable(best);
  }

  /**
   * The rank of a rule for a query, or {@link Long#MIN_VALUE} when it does not apply. Classes count 10 each, a
   * diagram wrapper in the path 1, an {@code element} rule -1 and a lone {@code root} rule -2.
   */
  static long score(List<String> path, Query q) {
    if (path.isEmpty()) {
      return Long.MIN_VALUE;
    }
    String last = path.get(path.size() - 1);
    long score = 0;
    if (path.size() == 1 && last.equals("root")) {
      return -2;
    }
    if (path.size() == 1 && last.equals("element")) {
      return -1;
    }
    if (path.size() == 1 && last.equals(q.diagram())) {
      return -1;
    }
    if (!matches(last, q)) {
      return Long.MIN_VALUE;
    }
    score += 10L * classCount(last);
    for (int i = 0; i < path.size() - 1; i++) {
      String seg = path.get(i);
      if (seg.equals(q.diagram())) {
        score += 1;
      } else if (seg.equals("root") || seg.equals("element")) {
        continue;
      } else if (matches(seg, q)) {
        score += 10L * classCount(seg);
      } else {
        return Long.MIN_VALUE;
      }
    }
    return score;
  }

  private static int classCount(String selector) {
    int n = 0;
    for (int i = 0; i < selector.length(); i++) {
      if (selector.charAt(i) == '.') {
        n++;
      }
    }
    return n;
  }

  /** Whether one selector token (possibly {@code node.green:depth(1)}) matches the element. */
  static boolean matches(String selector, Query q) {
    String s = selector;
    Matcher m = Regex.on(DEPTH, s);
    boolean hadDepth = false;
    while (m.find()) {
      hadDepth = true;
      if (q.depth() != Integer.parseInt(m.group(1))) {
        return false;
      }
    }
    s = Regex.replaceAll(Regex.on(DEPTH, s), "");
    String[] parts = Regex.split(s, "(?=\\.)");
    boolean any = false;
    for (String p : parts) {
      if (p.isEmpty()) {
        continue;
      }
      any = true;
      if (p.startsWith(".")) {
        if (!q.classes().contains(p.substring(1))) {
          return false;
        }
      } else if (!q.elements().contains(p)) {
        return false;
      }
    }
    return any || hadDepth;
  }

  /** Builds a sheet from already parsed rules (used by the reader). */
  static StyleSheet of(List<Rule> rules) {
    return new StyleSheet(rules);
  }

  /** A mutable accumulator for one rule while reading. */
  static final class Open {
    final List<String> path;
    final Map<String, String> properties = new LinkedHashMap<>();

    Open(List<String> path) {
      this.path = path;
    }
  }
}
