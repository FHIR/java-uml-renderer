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
package org.hl7.fhir.uml.graph;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.source.SourceLine;
import org.hl7.fhir.uml.style.SkinparamReader;

/**
 * Reads the statements every graph-family diagram shares: furniture (title, header, footer, caption, legend),
 * {@code skinparam}, {@code <style>}, {@code scale}, {@code mainframe}, {@code skin}, {@code sprite}, {@code !theme},
 * {@code hide} and {@code show}, and the layout direction. Text is kept raw as {@link Directive}s for the common
 * command and style readers; nothing is interpreted here.
 */
public final class SharedStatements {

  private final List<Directive> directives = new ArrayList<>();
  private final List<HideShow> visibility = new ArrayList<>();
  private boolean leftToRight;

  /** The shared statements in source order. */
  public List<Directive> directives() {
    return List.copyOf(directives);
  }

  /** The {@code hide} and {@code show} statements in source order. */
  public List<HideShow> visibility() {
    return List.copyOf(visibility);
  }

  /** True after {@code left to right direction} (and not reset by {@code top to bottom direction}). */
  public boolean leftToRight() {
    return leftToRight;
  }

  /**
   * Tries to read the statement {@code t} (trimmed, first line {@code sl}) as a shared one, reading following lines
   * from {@code cur} for multi-line forms.
   *
   * @return true when it was one (and has been consumed)
   * @throws GraphFail when a multi-line statement is never closed
   */
  public boolean accept(String t, SourceLine sl, LineCursor cur) {
    String lw = t.toLowerCase(Locale.ROOT);
    int sp = 0;
    while (sp < lw.length() && !Character.isWhitespace(lw.charAt(sp)) && lw.charAt(sp) != ':') {
      sp++;
    }
    String word = lw.substring(0, sp);
    switch (word) {
      case "title", "header", "footer", "caption" -> {
        return text(t, word, sl, cur, false);
      }
      case "left", "right", "center" -> {
        java.util.regex.Matcher m = Regex.on(ALIGNED, lw);
        if (m.matches()) {
          return text(t, m.group(1), sl, cur, true);
        }
        if (Regex.matches(lw, "^left\\s+to\\s+right\\s+direction$")) {
          leftToRight = true;
          return true;
        }
        return false;
      }
      case "top" -> {
        if (Regex.matches(lw, "^top\\s+to\\s+bottom\\s+direction$")) {
          leftToRight = false;
          return true;
        }
        return false;
      }
      case "legend" -> {
        if (!Regex.matches(lw, "^legend(\\s+(top|bottom))?(\\s+(left|right|center))?$")) {
          return false;
        }
        block("legend", t, sl, cur, "^end\\s*legend$");
        return true;
      }
      case "skinparam" -> {
        if (SkinparamReader.isNameOnly(t)) {
          throw GraphFail.syntax(sl);
        }
        if (t.endsWith("{")) {
          block("skinparam", t, sl, cur, "^}$");
        } else {
          directives.add(new Directive("skinparam", List.of(t), sl));
        }
        return true;
      }
      case "<style>" -> {
        block("style", t, sl, cur, "^</style>$");
        return true;
      }
      case "sprite", "!sprite" -> {
        if (t.endsWith("{")) {
          block("sprite", t, sl, cur, "^}$");
        } else if (lw.contains("<svg") && !lw.contains("</svg>")) {
          block("sprite", t, sl, cur, ".*</svg>.*");
        } else {
          directives.add(new Directive("sprite", List.of(t), sl));
        }
        return true;
      }
      case "!theme" -> {
        directives.add(new Directive("theme", List.of(t), sl));
        return true;
      }
      case "hide", "show" -> {
        String rest = t.substring(word.length()).strip();
        if (rest.isEmpty()) {
          throw GraphFail.syntax(sl);
        }
        visibility.add(HideShow.of(word.equals("hide") ? HideShow.Action.HIDE : HideShow.Action.SHOW, rest, sl));
        return true;
      }
      case "scale", "mainframe", "skin", "allowmixing", "allow_mixing" -> {
        if (lw.length() == word.length() || Character.isWhitespace(lw.charAt(word.length()))) {
          if (word.equals("scale")) {
            if (org.hl7.fhir.uml.model.CommonCommandParser.isScaleLink(t)) {
              return false;
            }
            String problem = org.hl7.fhir.uml.model.CommonCommandParser.scaleProblem(t);
            if (problem != null) {
              throw new GraphFail(problem, sl);
            }
          }
          if (!word.startsWith("allow")) {
            directives.add(new Directive(word, List.of(t), sl));
          }
          return true;
        }
        return false;
      }
      default -> {
        return false;
      }
    }
  }

  private static final Pattern ALIGNED = Regex.compile("^(?:left|right|center)\\s+(header|footer)\\b.*$");

  private boolean text(String t, String word, SourceLine sl, LineCursor cur, boolean aligned) {
    String after = aligned ? Regex.replaceFirst(t, "(?i)^(left|right|center)\\s+(header|footer)", "")
        : t.substring(word.length());
    if (after.startsWith(":")) {
      directives.add(new Directive(word, List.of(word + " " + after.substring(1).strip()), sl));
      return true;
    }
    if (!after.isEmpty() && !Character.isWhitespace(after.charAt(0))) {
      return false;
    }
    if (after.strip().isEmpty()) {
      block(word, t, sl, cur, "^end\\s*" + word + "$");
    } else {
      directives.add(new Directive(word, List.of(t), sl));
    }
    return true;
  }

  /** Reads lines up to the one that matches {@code endRegex} and keeps them all as one directive. */
  private void block(String keyword, String first, SourceLine sl, LineCursor cur, String endRegex) {
    Pattern end = Regex.compile(endRegex, Pattern.CASE_INSENSITIVE);
    List<String> out = new ArrayList<>();
    out.add(first);
    if (!endRegex.startsWith("^") && Regex.on(end, first).matches()) {
      directives.add(new Directive(keyword, out, sl));
      return;
    }
    while (cur.hasNext()) {
      SourceLine l = cur.take();
      out.add(l.text());
      if (Regex.on(end, l.text().strip()).matches()) {
        directives.add(new Directive(keyword, out, sl));
        return;
      }
    }
    throw new GraphFail("Syntax Error?", sl);
  }
}
