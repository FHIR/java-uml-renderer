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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.Issue;
import org.hl7.fhir.uml.source.SourceLine;

/**
 * The sprites a diagram defines (docs/spec/sprites.md, decision 1315). {@link #collect} reads the {@code sprite}
 * definitions out of the preprocessed lines before any family parser runs, so a use may precede its definition and
 * every family shares one store. The set that is current while a diagram is rendered is held in a thread-local scope
 * ({@link #within}); {@link CreoleParser} looks sprite tokens up in it. The scope is entered and left inside one
 * {@code render} call, so no state outlives it.
 */
public final class SpriteSet {

  /** A set with no sprite. */
  public static final SpriteSet EMPTY = new SpriteSet(Map.of());

  /**
   * What {@link #collect} found: the set, the problems with definitions, and the lines that remain for the family
   * parsers: those without the inline svg and library definitions, which are fully handled here.
   */
  public record Collected(SpriteSet set, List<Issue> issues, List<SourceLine> lines) {
    public boolean hasErrors() {
      return issues.stream().anyMatch(Issue::isError);
    }
  }

  private static final ThreadLocal<SpriteSet> CURRENT = new ThreadLocal<>();

  private static final Pattern DEFINITION = Pattern.compile("^\\s*sprite\\s+(\\S+)(?:\\s+(.*?))?\\s*$",
      Pattern.CASE_INSENSITIVE);
  private static final Pattern NAME = Pattern.compile("\\$?([A-Za-z0-9_-]+)");
  private static final Pattern JAR = Pattern.compile("jar:([^/\\s]+)/(\\S+)");

  private final Map<String, Sprite> byName;

  private SpriteSet(Map<String, Sprite> byName) {
    this.byName = byName;
  }

  /** The set of the diagram being rendered on this thread; {@link #EMPTY} outside a {@link #within} scope. */
  public static SpriteSet current() {
    SpriteSet s = CURRENT.get();
    return s == null ? EMPTY : s;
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

  /** The sprite called {@code name} (case sensitive), or null. */
  public Sprite find(String name) {
    return byName.get(name);
  }

  public boolean isEmpty() {
    return byName.isEmpty();
  }

  /**
   * Reads every {@code sprite} definition of {@code lines}: an inline {@code <svg>} (on one line or several), a
   * {@code jar:archimate/<name>} library sprite, or a pixel sprite (not supported: a warning, the sprite is not
   * defined). A later definition of a name replaces an earlier one. Errors: a malformed definition ({@code Syntax
   * Error?}), an unknown library name, an svg without a size or without its closing tag.
   */
  public static Collected collect(List<SourceLine> lines, String file) {
    List<Issue> issues = new ArrayList<>();
    Map<String, Sprite> sprites = new HashMap<>();
    List<SourceLine> rest = new ArrayList<>(lines.size());
    for (int i = 0; i < lines.size(); i++) {
      SourceLine sl = lines.get(i);
      String t = sl.text();
      Matcher m = t.length() < 7 || !t.stripLeading().regionMatches(true, 0, "sprite", 0, 6) ? null
          : DEFINITION.matcher(t);
      if (m == null || !m.matches()) {
        rest.add(sl);
        continue;
      }
      String rest0 = m.group(2) == null ? "" : m.group(2);
      Matcher nm = NAME.matcher(m.group(1));
      if (!nm.matches()) {
        if (m.group(1).startsWith("$") || rest0.startsWith("<svg") || rest0.startsWith("jar:")
            || rest0.startsWith("[")) {
          issues.add(sl.report(Issue.Severity.ERROR, file, "Syntax Error?"));
          continue;
        }
        rest.add(sl);
        continue;
      }
      String name = nm.group(1);
      if (rest0.regionMatches(true, 0, "<svg", 0, 4)) {
        StringBuilder svg = new StringBuilder(rest0);
        int j = i;
        while (!closed(svg) && ++j < lines.size()) {
          svg.append('\n').append(lines.get(j).text());
        }
        if (!closed(svg)) {
          issues.add(sl.report(Issue.Severity.ERROR, file, "Syntax Error?"));
          break;
        }
        i = j;
        SpriteSvg.Result r = SpriteSvg.parse(name, svg.toString());
        if (r.sprite() == null) {
          issues.add(sl.report(Issue.Severity.ERROR, file, r.error()));
        } else {
          sprites.put(name, r.sprite());
        }
      } else if (rest0.startsWith("jar:")) {
        Matcher jm = JAR.matcher(rest0);
        Sprite lib = jm.matches() && jm.group(1).equals("archimate") ? SpriteLibrary.archimate(jm.group(2)) : null;
        if (lib == null) {
          String what = jm.matches() ? jm.group(1) + "/" + jm.group(2) : rest0.substring(4);
          issues.add(sl.report(Issue.Severity.ERROR, file, "No such internal sprite: " + what));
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
    return new Collected(sprites.isEmpty() ? EMPTY : new SpriteSet(sprites), issues, rest);
  }

  private static boolean closed(CharSequence svg) {
    return svg.toString().toLowerCase(java.util.Locale.ROOT).contains("</svg>");
  }
}
