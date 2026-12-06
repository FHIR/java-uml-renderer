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
import java.util.List;
import java.util.Locale;
import org.hl7.fhir.uml.layout.Regex;

/**
 * Reads {@code <style> ... </style>} blocks one expanded line at a time (the family dispatcher offers every line here
 * before its own recognisers, as it does to {@link SkinparamReader}). {@link #accept} returns true for every line
 * that belongs to a block, including the two marker lines. The result is a {@link StyleSheet}; blocks are merged in
 * source order. Syntax per docs/spec/style-blocks.md section 1: nested {@code selector { property value }} blocks,
 * comma separated selectors, {@code Property: value}, a trailing {@code ;}, comment lines; a missing closing brace is
 * tolerated, a selector chain on one line and a property outside any block are errors, a block without
 * {@code </style>} is an error. Unknown properties and selectors are kept (the family decides what it uses). A block
 * that follows diagram content is read and dropped ({@link #setActive}).
 */
public final class StyleBlockReader {

  private final List<StyleSheet.Open> opens = new ArrayList<>();
  private final List<StyleWarning> errors = new ArrayList<>();

  private boolean inBlock;
  private int blockLine;
  private boolean active = true;
  private boolean inComment;
  /** One frame per open brace: the rules (one per comma alternative) that receive its properties. */
  private final List<List<StyleSheet.Open>> frames = new ArrayList<>();

  /**
   * Whether blocks seen from now on count. A family sets this to false once it has met a diagram statement: the
   * oracle ignores a block that stands after the content (STY-07/e).
   */
  public void setActive(boolean on) {
    this.active = on;
  }

  /** Most selector paths one reader keeps. */
  private static final int MAX_OPENS = 5_000;

  /** Offers one line; true when it belongs to a style block. */
  public boolean accept(int lineNo, String line) {
    String t = line.strip();
    if (!inBlock) {
      if (t.equalsIgnoreCase("<style>")) {
        inBlock = true;
        blockLine = lineNo;
        frames.clear();
        inComment = false;
        return true;
      }
      return false;
    }
    if (t.equalsIgnoreCase("</style>")) {
      inBlock = false;
      frames.clear();
      return true;
    }
    if (active) {
      body(lineNo, t);
    }
    return true;
  }

  /** Reports a block that never closed; call once after the last line. */
  public void finish() {
    if (inBlock) {
      errors.add(new StyleWarning(blockLine, "Close the style block with '</style>'"));
      inBlock = false;
    }
  }

  /** Errors found (they make the diagram fail, as in the reference output). */
  public List<StyleWarning> errors() {
    return List.copyOf(errors);
  }

  /** The rules read so far. */
  public StyleSheet sheet() {
    List<StyleSheet.Rule> out = new ArrayList<>();
    for (StyleSheet.Open o : opens) {
      if (!o.properties.isEmpty()) {
        out.add(new StyleSheet.Rule(o.path, o.properties, out.size()));
      }
    }
    return new StyleSheet(out);
  }

  private void body(int lineNo, String text) {
    String s = text;
    if (inComment) {
      int e = s.indexOf("'/");
      if (e < 0) {
        return;
      }
      inComment = false;
      s = s.substring(e + 2).strip();
    }
    if (s.startsWith("/'")) {
      int e = s.indexOf("'/", 2);
      if (e < 0) {
        inComment = true;
        return;
      }
      s = s.substring(e + 2).strip();
    }
    while (!s.isEmpty()) {
      if (s.startsWith("'")) {
        return;
      }
      if (s.startsWith("}")) {
        if (!frames.isEmpty()) {
          frames.remove(frames.size() - 1);
        }
        s = s.substring(1).strip();
        continue;
      }
      int brace = s.indexOf('{');
      int close = s.indexOf('}');
      if (brace >= 0 && (close < 0 || brace < close)) {
        if (!open(lineNo, s.substring(0, brace).strip())) {
          return;
        }
        s = s.substring(brace + 1).strip();
        continue;
      }
      String prop = close >= 0 ? s.substring(0, close) : s;
      property(lineNo, prop.strip());
      s = close >= 0 ? s.substring(close).strip() : "";
    }
  }

  private boolean open(int lineNo, String head) {
    List<String> selectors = new ArrayList<>();
    for (String part : Regex.split(head, ",")) {
      String p = part.strip().toLowerCase(Locale.ROOT);
      if (p.isEmpty()) {
        continue;
      }
      if (Regex.matches(p, ".*\\s.*")) {
        String first = Regex.split(p, "\\s+")[0];
        errors.add(new StyleWarning(lineNo,
            "Place style property '" + first + "' inside a selector block"));
        return false;
      }
      selectors.add(p);
    }
    if (selectors.isEmpty()) {
      selectors.add("element");
    }
    List<StyleSheet.Open> frame = new ArrayList<>();
    List<StyleSheet.Open> parents = frames.isEmpty() ? null : frames.get(frames.size() - 1);
    // every selector list multiplies the rules below it (a, b { c, d { ... } } gives four paths): bounded so that
    // a hostile block cannot grow without limit (decision 1200)
    long needed = (long) selectors.size() * (parents == null ? 1 : parents.size());
    if (opens.size() + needed > MAX_OPENS) {
      errors.add(new StyleWarning(lineNo, "Error in style definition: too many nested selectors"));
      return false;
    }
    for (String sel : selectors) {
      if (parents == null) {
        frame.add(create(List.of(sel)));
      } else {
        for (StyleSheet.Open p : parents) {
          List<String> path = new ArrayList<>(p.path);
          path.add(sel);
          frame.add(create(path));
        }
      }
    }
    frames.add(frame);
    return true;
  }

  private StyleSheet.Open create(List<String> path) {
    StyleSheet.Open o = new StyleSheet.Open(path);
    opens.add(o);
    return o;
  }

  private void property(int lineNo, String text) {
    if (text.isEmpty()) {
      return;
    }
    if (frames.isEmpty()) {
      String name = Regex.split(text, "[\\s:]")[0];
      errors.add(new StyleWarning(lineNo,
          "Place style property '" + name + "' inside a selector block"));
      return;
    }
    int i = 0;
    while (i < text.length() && !Character.isWhitespace(text.charAt(i)) && text.charAt(i) != ':') {
      i++;
    }
    String name = text.substring(0, i).toLowerCase(Locale.ROOT);
    String value = text.substring(i).strip();
    if (value.startsWith(":")) {
      value = value.substring(1).strip();
    }
    while (value.endsWith(";")) {
      value = value.substring(0, value.length() - 1).strip();
    }
    for (StyleSheet.Open o : frames.get(frames.size() - 1)) {
      o.properties.put(name, value);
    }
  }
}
