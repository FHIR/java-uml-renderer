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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hl7.fhir.uml.source.SourceLine;

/**
 * Reads the note statements shared by state and legacy activity diagrams: {@code note right of A : text}, a block
 * closed by {@code end note}, {@code note on link}, a note with only a side (attached to the previous element), and
 * floating notes ({@code note "text" as N}, {@code note as N}).
 */
public final class NoteReader {

  private static final String KW = "^(?:floating\\s+)?(?:note|hnote|rnote)";
  private static final Pattern OF = Pattern.compile(
      KW + "\\s+(left|right|top|bottom)\\s+of\\s+", Pattern.CASE_INSENSITIVE);
  private static final Pattern ON_LINK = Pattern.compile(
      KW + "(?:\\s+(left|right|top|bottom))?\\s+on\\s+link", Pattern.CASE_INSENSITIVE);
  private static final Pattern SIDE = Pattern.compile(
      KW + "\\s+(left|right|top|bottom)", Pattern.CASE_INSENSITIVE);
  private static final Pattern FLOAT_TEXT = Pattern.compile(
      KW + "\\s+\"([^\"]*)\"\\s+as\\s+(\\S+)(?:\\s+(#\\S+))?$", Pattern.CASE_INSENSITIVE);
  private static final Pattern FLOAT_BLOCK = Pattern.compile(
      KW + "\\s+as\\s+(\\S+)(?:\\s+(#\\S+))?$", Pattern.CASE_INSENSITIVE);
  private static final Pattern END_NOTE = Pattern.compile("^end\\s*note$", Pattern.CASE_INSENSITIVE);
  private static final Pattern STARTS_NOTE = Pattern.compile("^(?:floating\\s+)?(?:note|hnote|rnote)(?:\\s.*)?$",
      Pattern.CASE_INSENSITIVE);

  private NoteReader() {
  }

  /** True when the statement starts with the note keyword (it may still be malformed). */
  public static boolean startsNote(String t) {
    return STARTS_NOTE.matcher(t).matches();
  }

  /**
   * Reads a note statement; follows with its block lines when it has no {@code :} text.
   *
   * @return the note, or null when {@code t} is not a note header (the caller decides what it is)
   * @throws GraphFail when a block is not closed
   */
  public static GraphNote read(String t, SourceLine sl, LineCursor cur) {
    Matcher m = OF.matcher(t);
    NoteHeader.Target target = m.lookingAt() ? NoteHeader.target(t, m.end(), false) : null;
    if (target != null) {
      return build(pos(m.group(1)), unquote(target.name()), false, "", target.tail().extras(), target.tail().text(),
          sl, cur);
    }
    m = ON_LINK.matcher(t);
    NoteHeader.Tail tail = m.lookingAt() ? NoteHeader.tail(t, m.end()) : null;
    if (tail != null) {
      return build(m.group(1) == null ? GraphNote.Position.NONE : pos(m.group(1)), "", true, "", tail.extras(),
          tail.text(), sl, cur);
    }
    m = FLOAT_TEXT.matcher(t);
    if (m.matches()) {
      return new GraphNote(GraphNote.Position.NONE, "", false, m.group(2), m.group(3) == null ? "" : m.group(3), "",
          List.of(m.group(1)), sl);
    }
    m = FLOAT_BLOCK.matcher(t);
    if (m.matches()) {
      return new GraphNote(GraphNote.Position.NONE, "", false, m.group(1), m.group(2) == null ? "" : m.group(2), "",
          block(sl, cur), sl);
    }
    m = SIDE.matcher(t);
    tail = m.lookingAt() ? NoteHeader.tail(t, m.end()) : null;
    if (tail != null) {
      return build(pos(m.group(1)), "", false, "", tail.extras(), tail.text(), sl, cur);
    }
    if (t.toLowerCase(Locale.ROOT).matches("^(?:floating\\s+)?(?:note|hnote|rnote)$")) {
      return new GraphNote(GraphNote.Position.NONE, "", false, "", "", "", block(sl, cur), sl);
    }
    return null;
  }

  private static GraphNote build(GraphNote.Position p, String target, boolean onLink, String alias, String extra,
      String text, SourceLine sl, LineCursor cur) {
    String colour = "";
    String url = "";
    for (String tok : extra == null ? new String[0] : extra.strip().split("\\s+")) {
      if (tok.startsWith("#")) {
        colour = tok;
      } else if (tok.startsWith("[[")) {
        url = tok;
      }
    }
    List<String> lines = text != null ? List.of(text.strip()) : block(sl, cur);
    return new GraphNote(p, target, onLink, alias, colour, url, lines, sl);
  }

  private static List<String> block(SourceLine sl, LineCursor cur) {
    List<String> out = new ArrayList<>();
    while (cur.hasNext()) {
      SourceLine l = cur.take();
      if (END_NOTE.matcher(l.text().strip()).matches()) {
        return out;
      }
      out.add(l.text().strip());
    }
    throw new GraphFail("Syntax Error?", sl);
  }

  private static GraphNote.Position pos(String s) {
    return GraphNote.Position.valueOf(s.toUpperCase(Locale.ROOT));
  }

  private static String unquote(String s) {
    return s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"") ? s.substring(1, s.length() - 1) : s;
  }
}
